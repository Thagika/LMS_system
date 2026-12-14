package com.lms.lms_backend.auth;

import com.lms.lms_backend.BaseIntegrationTest;
import com.lms.lms_backend.security.jwt.JwtService;
import com.lms.lms_backend.security.jwt.auth.dto.AuthenticationRequest;
import com.lms.lms_backend.security.jwt.auth.dto.RegisterRequest;
import com.lms.lms_backend.user.Role;
import com.lms.lms_backend.user.User;
import com.lms.lms_backend.user.UserRepository;
import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.emptyOrNullString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ActiveProfiles("test")
@TestPropertySource(properties = {
        "spring.datasource.driver-class-name=org.postgresql.Driver",
        "spring.jpa.database-platform=org.hibernate.dialect.PostgreSQLDialect"
})
@DisplayName("AuthenticationController Integration Tests")
public class AuthIT extends BaseIntegrationTest {

    @LocalServerPort
    private int port;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    @BeforeEach
    void setUp() {
        RestAssured.port = port;
        RestAssured.basePath = "/api/v1/auth";
        userRepository.deleteAll();
    }

    @Nested
    @DisplayName("POST /api/v1/auth/register")
    class RegisterEndpointTests {

        @Test
        @DisplayName("Should persist user with encoded password, USER role, and return valid JWT when request is valid")
        void shouldReturnValidJwtAndPersistUserWhenRegisterRequestIsValid() {
            // Arrange
            RegisterRequest request = RegisterRequest.builder()
                    .firstname("Alice")
                    .lastname("Perera")
                    .email("alice.perera@lms.lk")
                    .password("StrongPass123!")
                    .build();

            // Act
            String token = given()
                    .contentType(ContentType.JSON)
                    .body(request)
                    .when()
                    .post("/register")
                    .then()
                    .statusCode(HttpStatus.OK.value())
                    .contentType(ContentType.JSON)
                    .body("token", not(emptyOrNullString()))
                    .extract()
                    .path("token");

            // Assert
            User savedUser = userRepository.findByEmailAndIsActiveTrue("alice.perera@lms.lk", User.class)
                    .orElseThrow(() -> new AssertionError("Registered user should be persisted and active"));

            assertEquals("Alice", savedUser.getFirstName());
            assertEquals("Perera", savedUser.getLastName());
            assertEquals("alice.perera@lms.lk", savedUser.getEmail());
            assertEquals(Role.USER, savedUser.getRole());
            assertTrue(savedUser.isActive());
            assertNotNull(savedUser.getCreatedDate());
            assertNotEquals("StrongPass123!", savedUser.getPassword());
            assertTrue(passwordEncoder.matches("StrongPass123!", savedUser.getPassword()));

            assertEquals("alice.perera@lms.lk", jwtService.extractUserEmail(token));
            assertEquals(Role.USER.name(), jwtService.extractClaim(token, claims -> claims.get("role", String.class)));
            assertTrue(jwtService.isTokenValid(token, savedUser));

            given()
                    .basePath("")
                    .header("Authorization", "Bearer " + token)
                    .when()
                    .get("/api/v1/demo-controller")
                    .then()
                    .statusCode(HttpStatus.OK.value());
        }

        @Test
        @DisplayName("Should return 409 Conflict and not create duplicate user when email is already registered")
        void shouldReturnConflictWhenEmailAlreadyExists() {
            // Arrange
            User existingUser = User.builder()
                    .firstName("Existing")
                    .lastName("User")
                    .email("duplicate@lms.lk")
                    .password(passwordEncoder.encode("ExistingPass123!"))
                    .role(Role.USER)
                    .isActive(true)
                    .build();
            userRepository.save(existingUser);

            RegisterRequest duplicateRequest = RegisterRequest.builder()
                    .firstname("Another")
                    .lastname("Person")
                    .email("duplicate@lms.lk")
                    .password("NewPass123!")
                    .build();

            // Act & Assert
            given()
                    .contentType(ContentType.JSON)
                    .body(duplicateRequest)
                    .when()
                    .post("/register")
                    .then()
                    .statusCode(HttpStatus.CONFLICT.value())
                    .body("status", equalTo(HttpStatus.CONFLICT.value()))
                    .body("message", equalTo("The email duplicate@lms.lk is already registered."))
                    .body("timestamp", notNullValue());

            assertEquals(1, userRepository.count());
        }

        @Test
        @DisplayName("Should reject registration and not persist user when required fields are blank")
        void shouldRejectRegistrationWhenRequiredFieldsAreBlank() {
            // Arrange
            RegisterRequest invalidRequest = RegisterRequest.builder()
                    .firstname("")
                    .lastname("")
                    .email("")
                    .password("StrongPass123!")
                    .build();

            // Act & Assert
            given()
                    .contentType(ContentType.JSON)
                    .body(invalidRequest)
                    .when()
                    .post("/register")
                    .then()
                    .statusCode(greaterThanOrEqualTo(HttpStatus.BAD_REQUEST.value()));

            assertEquals(0, userRepository.count());
        }

        @Test
        @DisplayName("Should return 400 Bad Request when request body is malformed JSON")
        void shouldReturnBadRequestWhenRegisterPayloadIsMalformedJson() {
            // Arrange
            String malformedJson = "{ \"firstname\": \"Alice\", ";

            // Act & Assert
            given()
                    .contentType(ContentType.JSON)
                    .body(malformedJson)
                    .when()
                    .post("/register")
                    .then()
                    .statusCode(HttpStatus.BAD_REQUEST.value());

            assertEquals(0, userRepository.count());
        }
    }

    @Nested
    @DisplayName("POST /api/v1/auth/authenticate")
    class AuthenticateEndpointTests {

        @Test
        @DisplayName("Should return valid JWT with user role claim when active user provides valid credentials")
        void shouldReturnValidJwtWhenCredentialsAreValidForActiveUser() {
            // Arrange
            User student = User.builder()
                    .firstName("Kasun")
                    .lastName("Silva")
                    .email("kasun.silva@lms.lk")
                    .password(passwordEncoder.encode("StudentPass123!"))
                    .role(Role.STUDENT)
                    .isActive(true)
                    .build();
            userRepository.save(student);

            AuthenticationRequest request = AuthenticationRequest.builder()
                    .email("kasun.silva@lms.lk")
                    .password("StudentPass123!")
                    .build();

            // Act
            String token = given()
                    .contentType(ContentType.JSON)
                    .body(request)
                    .when()
                    .post("/authenticate")
                    .then()
                    .statusCode(HttpStatus.OK.value())
                    .contentType(ContentType.JSON)
                    .body("token", not(emptyOrNullString()))
                    .extract()
                    .path("token");

            // Assert
            assertEquals("kasun.silva@lms.lk", jwtService.extractUserEmail(token));
            assertEquals(Role.STUDENT.name(), jwtService.extractClaim(token, claims -> claims.get("role", String.class)));
            assertTrue(jwtService.isTokenValid(token, student));

            given()
                    .basePath("")
                    .header("Authorization", "Bearer " + token)
                    .when()
                    .get("/api/v1/demo-controller")
                    .then()
                    .statusCode(HttpStatus.OK.value());
        }

        @Test
        @DisplayName("Should authenticate newly registered user and issue a valid JWT")
        void shouldAuthenticateUserAfterRegistration() {
            // Arrange
            RegisterRequest registerRequest = RegisterRequest.builder()
                    .firstname("Nimali")
                    .lastname("Fernando")
                    .email("nimali.fernando@lms.lk")
                    .password("SecurePass456!")
                    .build();

            given()
                    .contentType(ContentType.JSON)
                    .body(registerRequest)
                    .when()
                    .post("/register")
                    .then()
                    .statusCode(HttpStatus.OK.value());

            AuthenticationRequest authRequest = AuthenticationRequest.builder()
                    .email("nimali.fernando@lms.lk")
                    .password("SecurePass456!")
                    .build();

            // Act
            String loginToken = given()
                    .contentType(ContentType.JSON)
                    .body(authRequest)
                    .when()
                    .post("/authenticate")
                    .then()
                    .statusCode(HttpStatus.OK.value())
                    .contentType(ContentType.JSON)
                    .body("token", not(emptyOrNullString()))
                    .extract()
                    .path("token");

            // Assert
            User persistedUser = userRepository.findByEmailAndIsActiveTrue("nimali.fernando@lms.lk", User.class)
                    .orElseThrow(() -> new AssertionError("Registered user should exist"));

            assertEquals("nimali.fernando@lms.lk", jwtService.extractUserEmail(loginToken));
            assertEquals(Role.USER.name(), jwtService.extractClaim(loginToken, claims -> claims.get("role", String.class)));
            assertTrue(jwtService.isTokenValid(loginToken, persistedUser));
        }

        @Test
        @DisplayName("Should return 401 Unauthorized when password is incorrect for existing active user")
        void shouldReturnUnauthorizedWhenPasswordIsIncorrect() {
            // Arrange
            User user = User.builder()
                    .firstName("Kamal")
                    .lastName("Jayasinghe")
                    .email("kamal@lms.lk")
                    .password(passwordEncoder.encode("CorrectPass123!"))
                    .role(Role.USER)
                    .isActive(true)
                    .build();
            userRepository.save(user);

            AuthenticationRequest request = AuthenticationRequest.builder()
                    .email("kamal@lms.lk")
                    .password("WrongPass999!")
                    .build();

            // Act & Assert
            given()
                    .contentType(ContentType.JSON)
                    .body(request)
                    .when()
                    .post("/authenticate")
                    .then()
                    .statusCode(HttpStatus.UNAUTHORIZED.value())
                    .body("error", equalTo("Bad credentials please Register if doesnt contain an account"));
        }

        @Test
        @DisplayName("Should return 401 Unauthorized when email does not exist")
        void shouldReturnUnauthorizedWhenEmailDoesNotExist() {
            // Arrange
            AuthenticationRequest request = AuthenticationRequest.builder()
                    .email("nonexistent@lms.lk")
                    .password("AnyPassword123!")
                    .build();

            // Act & Assert
            given()
                    .contentType(ContentType.JSON)
                    .body(request)
                    .when()
                    .post("/authenticate")
                    .then()
                    .statusCode(HttpStatus.UNAUTHORIZED.value())
                    .body("error", equalTo("Bad credentials please Register if doesnt contain an account"));
        }

        @Test
        @DisplayName("Should return 401 Unauthorized when user account is inactive even with valid password")
        void shouldReturnUnauthorizedWhenUserAccountIsInactive() {
            // Arrange
            User inactiveUser = User.builder()
                    .firstName("Inactive")
                    .lastName("Member")
                    .email("inactive@lms.lk")
                    .password(passwordEncoder.encode("ValidPass123!"))
                    .role(Role.STUDENT)
                    .isActive(false)
                    .build();
            userRepository.save(inactiveUser);

            AuthenticationRequest request = AuthenticationRequest.builder()
                    .email("inactive@lms.lk")
                    .password("ValidPass123!")
                    .build();

            // Act & Assert
            given()
                    .contentType(ContentType.JSON)
                    .body(request)
                    .when()
                    .post("/authenticate")
                    .then()
                    .statusCode(HttpStatus.UNAUTHORIZED.value())
                    .body("error", equalTo("Bad credentials please Register if doesnt contain an account"));
        }

        @Test
        @DisplayName("Should return 400 Bad Request when authentication payload is malformed JSON")
        void shouldReturnBadRequestWhenAuthenticatePayloadIsMalformedJson() {
            // Arrange
            String malformedJson = "{ \"email\": \"kamal@lms.lk\" ";

            // Act & Assert
            given()
                    .contentType(ContentType.JSON)
                    .body(malformedJson)
                    .when()
                    .post("/authenticate")
                    .then()
                    .statusCode(HttpStatus.BAD_REQUEST.value());
        }
    }
}
