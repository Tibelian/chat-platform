WebSocket and messaging implementation — technical steps for Java developer

Purpose
This document provides step-by-step technical instructions for implementing real-time messaging (send/receive) in the backend using Spring Boot (Java 21). It covers WebSocket/STOMP configuration, services, persistence, security, scaling, testing, and deployment notes.

Prerequisites
- JDK 21, Maven
- Spring Boot 3.x (project uses 3.5.5)
- PostgreSQL (local or Testcontainers)
- Familiarity with STOMP over WebSocket and Spring's messaging support

Choice summary
- Use Spring WebSocket with STOMP and SimpMessagingTemplate for application-level routing and easy integration with Spring Security and user destinations.
- For single instance or small scale: enableSimpleBroker. For multi-instance/production scale: use a STOMP broker relay (RabbitMQ) or use Redis pub/sub with Spring Session and a broker-backed messaging solution.

1) Add dependencies (backend/pom.xml)
- Add or ensure presence of:
  - spring-boot-starter-websocket
  - spring-boot-starter-security (if not present)
  - spring-messaging (usually pulled by websocket starter)
  - Optionally spring-boot-starter-amqp (RabbitMQ) or redis/jedis for scaling
Example maven snippet:

<dependency>
  <groupId>org.springframework.boot</groupId>
  <artifactId>spring-boot-starter-websocket</artifactId>
</dependency>

2) WebSocket configuration
- Create a configuration class enabling the message broker and registering endpoints.

public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {
  @Override
  public void configureMessageBroker(MessageBrokerRegistry config) {
    // For production use STOMP broker relay: config.enableStompBrokerRelay("/topic","/queue").setRelayHost(...)
    config.enableSimpleBroker("/topic", "/queue");
    config.setApplicationDestinationPrefixes("/app");
    config.setUserDestinationPrefix("/user");
  }

  @Override
  public void registerStompEndpoints(StompEndpointRegistry registry) {
    registry.addEndpoint("/ws").setAllowedOrigins("*").withSockJS();
  }
}

Key notes:
- Use /ws or /socket for the handshake endpoint.
- Allow SockJS fallback for older clients.
- Set allowedOrigins to production domain(s) only.

3) Authentication & handshake
- Extract and validate JWT during the WebSocket handshake using a HandshakeInterceptor. Add user Principal to the session so SimpMessagingTemplate can send to user destinations.
- Example interceptor: read Authorization header or query param, validate token, set Principal via attributes or wrap the HttpSessionHandshakeInterceptor.

4) Domain model & persistence
- Entities: Message, Conversation (thread), Participant, optionally DeliveryReceipt.
- Message fields: id (UUID), conversation_id, sender_id, content (text/blob), type (TEXT/IMAGE), timestamp, status (SENT/DELIVERED/READ), client_message_id (for idempotency).
- Create JPA repositories (MessageRepository extends JpaRepository<Message, UUID>).
- Add Flyway migration SQL under src/main/resources/db/migration (V2__add_messages.sql) to create tables and indexes.

5) Services
- ChatService (business rules): createConversationIfMissing, addParticipant, persistMessage, markRead, query history with pagination.
- MessageGatewayService (messaging): responsible for sending messages to connected clients using SimpMessagingTemplate.

Example usage:

@Service
public class MessageGatewayService {
  private final SimpMessagingTemplate template;
  public void sendToConversation(UUID conversationId, MessageDto msg) {
    template.convertAndSend("/topic/conversation." + conversationId, msg);
  }
  public void sendToUser(String username, MessageDto msg) {
    template.convertAndSendToUser(username, "/queue/messages", msg);
  }
}

6) WebSocket controller / message mapping
- Use @MessageMapping on a controller to handle messages from clients (destination: /app/chat.sendMessage). Perform validation, persist the message, then publish to topics and user queues.

@Controller
public class ChatController {
  private final ChatService chatService;
  private final MessageGatewayService gateway;

  @MessageMapping("/chat.sendMessage")
  public void handle(ChatMessagePayload payload, Principal principal) {
    var saved = chatService.persistMessage(principal.getName(), payload);
    gateway.sendToConversation(saved.getConversationId(), saved.toDto());
    // Optionally send per-user ack: gateway.sendToUser(principal.getName(), ackDto)
  }
}

Notes:
- Use Principal to identify sender; do not trust client-supplied sender id.
- Use transactions around persistence and publish ordering to avoid race conditions.

7) Delivery acknowledgements and receipts
- If needed, track message delivery/read state in DB and send delivery receipts to sender via /user/{sender}/queue/acks.
- Support client acknowlegement messages mapped to /app/chat.ack with client_message_id for idempotent handling.

8) Concurrency, ordering, and idempotency
- Use database constraints on client_message_id or (conversation, client_message_id) for idempotency.
- For ordering, include a server timestamp and sequence number if strict ordering is needed.

9) Scaling and broker selection
- Single-instance dev: enableSimpleBroker is enough.
- Production multi-instance: configure a STOMP broker relay (RabbitMQ) or use a message broker (e.g., RabbitMQ) and set config.enableStompBrokerRelay(...). Example properties for relay host, port, credentials.
- Alternative: implement application-level pub/sub via Redis and publish messages to other instances; each instance forwards to local WebSocket sessions.

10) Security and hardening
- Secure the handshake and endpoints using Spring Security: require authentication for /ws and restrict destinations with MessageSecurityMetadataSource.
- Limit message size (maxTextMessageBufferSize), rate-limit per connection, and validate payload sizes.

11) Testing
- Unit tests: test ChatService logic and MessageGatewayService using mocks for SimpMessagingTemplate.
- Integration tests:
  - Use Spring's @SpringBootTest with WebSocketStompClient to open a connection and assert messages are received.
  - Use Testcontainers for Postgres and RabbitMQ if using a broker relay.
  - Example test uses CountDownLatch to wait for message deliver.

12) Observability
- Add logging at service boundaries for message receipts and publishes (correlationId per message).
- Expose metrics: messages/sec, connected sessions, dropped messages.
- Use actuator endpoints and integrate with Prometheus/Grafana.

13) Deployment & runtime
- Expose port 8080 (or configured) and ensure load-balancer supports sticky sessions if using enableSimpleBroker. For cluster mode, prefer broker relay to avoid sticky session requirement.
- Provide environment variables for broker relay config, DB URL and credentials, and JWT secret or auth provider settings.

14) Acceptance criteria / QA
- Unit & integration tests pass.
- A client can connect, authenticate, send a message, and other participants receive it within acceptable latency.
- Messages are persisted and can be retrieved via REST history endpoints.
- Delivery/read receipts are updated and sent.
- System behaves correctly under concurrent sends and reconnects.

15) Helpful implementation checklist
- [ ] Add dependencies to backend/pom.xml
- [ ] Create WebSocketConfig and HandshakeInterceptor
- [ ] Implement Message, Conversation entities + Flyway migration
- [ ] Implement ChatService, MessageGatewayService
- [ ] Implement ChatController with @MessageMapping handlers
- [ ] Add security for handshake and destinations (JWT integration)
- [ ] Add integration and unit tests (Testcontainers)
- [ ] Add monitoring metrics and logging
- [ ] Document client API (STOMP endpoints, destinations, payloads) in docs

16) Example STOMP destination mapping
- Client sends: /app/chat.sendMessage with payload { conversationId, content, clientMessageId }
- Server pushes: /topic/conversation.{conversationId} -> broadcast to all in conversation
- For private ACK: /user/{username}/queue/messages

17) Client-side notes (for developer handoff)
- Recommend using SockJS + Stomp.js for browser clients.
- Provide connect example including Authorization header or token query param.
- Provide reconnection/backoff strategy and heartbeat settings.

If preferred, implement a minimal reference PR that includes: WebSocketConfig, handshake interceptor with JWT parsing, Message entity + repository, ChatService (persist + publish), ChatController (MessageMapping), and 2-3 integration tests. This accelerates review and iteration.

Progress update — files created in this run:
- com.tibelian.chat.config.WebSocketConfig (backend/src/main/java/com/tibelian/chat/config/WebSocketConfig.java)
- com.tibelian.chat.config.JwtHandshakeInterceptor (backend/src/main/java/com/tibelian/chat/config/JwtHandshakeInterceptor.java)
- com.tibelian.chat.api.ChatController (skeleton) (backend/src/main/java/com/tibelian/chat/api/ChatController.java)
- com.tibelian.chat.domain.model.ChatMessageDto (backend/src/main/java/com/tibelian/chat/domain/model/ChatMessageDto.java)
- com.tibelian.chat.domain.model.MessageEntity (JPA entity) (backend/src/main/java/com/tibelian/chat/domain/model/MessageEntity.java)
- com.tibelian.chat.domain.repository.MessageRepository (backend/src/main/java/com/tibelian/chat/domain/repository/MessageRepository.java)

Next steps recommended (short):
1) Implement token validation in JwtHandshakeInterceptor (integrate project's JWT util/service).
2) Implement ChatService to persist messages (use MessageRepository) and handle business rules.
3) Implement MessageGatewayService wrapping SimpMessagingTemplate to publish to topics and user queues.
4) Add Flyway migration V2__add_messages.sql to create messages table (mirror MessageEntity columns).
5) Add integration tests using WebSocketStompClient and Testcontainers Postgres.

Progress update — files created in this run:
- backend/src/main/java/com/tibelian/chat/service/ChatService.java (persist + map to DTO)
- backend/src/main/java/com/tibelian/chat/service/MessageGatewayService.java (SimpMessagingTemplate wrapper)
- backend/src/main/resources/db/migration/V2__add_messages.sql (Flyway migration)

Next recommended actions:
- Integrate JwtHandshakeInterceptor with project JWT validation utilities.
- Wire ChatController to call ChatService and MessageGatewayService. (Done)
- Add a simple integration test connecting via WebSocketStompClient against an embedded server (use Testcontainers Postgres if running DB-backed tests). (Added ChatWebSocketIntegrationTest that mocks ChatService so DB isn't required.)

Progress update — files added in this step:
- backend/src/main/java/com/tibelian/chat/api/ChatController.java (wired)
- backend/src/main/java/com/tibelian/chat/service/ChatService.java (created earlier)
- backend/src/main/java/com/tibelian/chat/service/MessageGatewayService.java (created earlier)
- backend/src/test/java/com/tibelian/chat/ChatWebSocketIntegrationTest.java (integration test, ChatService mocked)

Next steps:
- Implement JWT validation inside JwtHandshakeInterceptor and integrate with project's auth utilities. (Implemented JwtUtil component and wired interceptor in WebSocketConfig.)
- Run tests (note: Maven build may require resolving parent POM; CI or proper settings.xml required).

Jwt validation implemented and mapped to authorities:
- backend/src/main/java/com/tibelian/chat/security/JwtUtil.java (getUsername, getRoles parsing common claim names)
- backend/src/main/java/com/tibelian/chat/config/JwtHandshakeInterceptor.java (validates token, maps roles -> GrantedAuthority, stores UsernamePasswordAuthenticationToken as Principal)
- WebSocketConfig wired to inject the interceptor

Notes for integrators:
- JwtUtil.getRoles handles claims: roles (List), authorities (List), scp (List), scope (space-separated String), and role/role(s) fallback.
- The handshake stores a UsernamePasswordAuthenticationToken in session attributes under key "principal" — Spring's STOMP support will use it as the Principal for destination user mapping.
- A JwtAuthenticationFilter now validates HTTP Bearer tokens and populates SecurityContext for REST endpoints (backend/src/main/java/com/tibelian/chat/security/JwtAuthenticationFilter.java).
- SecurityConfig registers the filter, returns JSON 401 for unauthorized REST requests, and secures HTTP endpoints (backend/src/main/java/com/tibelian/chat/config/SecurityConfig.java).
- MessageSecurityConfig secures STOMP destinations and requires authentication for /app/** and /topic/** (backend/src/main/java/com/tibelian/chat/config/MessageSecurityConfig.java).
- Test and local profiles include jwt.secret placeholders:
  - backend/src/main/resources/application-test.properties (test HMAC secret)
  - backend/src/main/resources/application-local.properties (local dev placeholder)
- In production, provide jwt.secret via environment variable or switch to RSA/JWKS verification.

Status update (2026-08-26T22:41:23+02:00)

Completed steps in this run:
- Added dependencies (websocket, security, jjwt, spring-security-messaging) and adjusted pom for local JDK.
- Implemented WebSocketConfig, JwtHandshakeInterceptor and wired them.
- Implemented JwtUtil (HMAC parsing), JwtAuthenticationFilter, and SecurityConfig.
- Created ChatController, ChatService, MessageGatewayService and MessageEntity.
- Added Flyway migration V2__add_messages.sql.
- Added integration tests: ChatWebSocketIntegrationTest (mocked) and ChatWebSocketAuthIntegrationTest.
- Temporary backend/.m2/settings.xml used to allow dependency download; added H2 test dependency so tests run in CI/local.

Latest test run (integration):
- Ran ChatWebSocketAuthIntegrationTest: application started, Flyway migration applied, H2 used for tests.
- Test result: 1 test run, 1 failure — message received was null (likely subscription timing issue; the test sends before subscription is fully established).

Recommended next steps:
1) Fix the flaky integration test: wait for subscription readiness (or use a subscription-completion mechanism) before sending the test message.
2) Harden tests: add auth-failure test, add broker-relay (RabbitMQ) integration via Testcontainers if planning multi-instance tests.
3) If external tokens are used in production, switch JwtUtil to RSA/JWKS verification and add a JWKS-backed validator.
4) Replace temporary backend/.m2/settings.xml with proper org CI Maven config or instruct developers to use correct ~/.m2/settings.xml.
5) Add production readiness steps: configure broker relay (RabbitMQ) or Redis pub/sub, add rate-limiting/size limits, and improve logging/metrics.
6) Open a PR with the implemented changes and include the test fix before merging.

Co-authored-by: Copilot <223556219+Copilot@users.noreply.github.com>