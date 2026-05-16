# Secure Web Application — Spring Boot Assignment

## Overview

This project demonstrates how to secure a web application against two common security threats:
- Social engineering attacks such as phishing emails targeting employee credentials
- SQL injection attacks targeting a vulnerable web application

The solution is implemented using Spring Boot with HTTPS, a keystore, and Spring Security with JWT authentication.

---

## Project Structure

```
secure-app/
├── src/main/java/com/project1/secure_app/
│   ├── config/
│   │   └── SecurityConfig.java
│   ├── controller/
│   │   └── AuthController.java
│   ├── dto/
│   │   ├── LoginRequest.java
│   │   └── RegisterRequest.java
│   ├── model/
│   │   └── User.java
│   ├── repository/
│   │   └── UserRepository.java
│   └── security/
│       ├── JwtAuthFilter.java
│       └── JwtUtil.java
├── src/main/resources/
│   ├── application.properties
│   └── keystore.p12
└── pom.xml
```

---

## How to Run

**1. Generate the keystore (run once):**
```bash
keytool -genkeypair -alias assignment -keyalg RSA -keysize 2048 -storetype PKCS12 -keystore src/main/resources/keystore.p12 -validity 365 -storepass password123 -dname "CN=localhost, OU=Student, O=University, L=City, ST=State, C=US"
```

**2. Run the application:**
```bash
.\mvnw spring-boot:run
```

**3. The app runs at:** `https://localhost:8443`

---

## Threat 1: Social Engineering / Phishing Attack

### The Attack

An attacker sends a well-crafted phishing email pretending to be from the IT department, asking employees to submit their login credentials. If an employee falls for this and submits their credentials, the attacker gains unauthorized access to the system.

### Mitigations Implemented

**1. HTTPS with Keystore**

All communication between the client and server is encrypted using HTTPS. A PKCS12 keystore was generated using the Java `keytool` command:

```bash
keytool -genkeypair -alias assignment -keyalg RSA -keysize 2048 \
-storetype PKCS12 -keystore src/main/resources/keystore.p12 \
-validity 365 -storepass password123
```

This ensures that even if an attacker intercepts network traffic, credentials cannot be read in plain text. Spring Boot was configured to use this keystore in `application.properties`:

```properties
server.port=8443
server.ssl.enabled=true
server.ssl.key-store=classpath:keystore.p12
server.ssl.key-store-password=password123
server.ssl.key-store-type=PKCS12
server.ssl.key-alias=assignment
```

**2. BCrypt Password Hashing**

Passwords are never stored in plain text. Even if the database is compromised, passwords cannot be recovered without cracking each hash individually. BCrypt with a cost factor of 12 is used:

```java
@Bean
public PasswordEncoder passwordEncoder() {
    return new BCryptPasswordEncoder(12);
}
```

When a user registers, their password is hashed before being saved:
```java
user.setPasswordHash(passwordEncoder.encode(req.password()));
```

**3. JWT Authentication with Short Expiry**

When a user logs in successfully, a JSON Web Token (JWT) is issued with a 15-minute expiry. This means that even if a phished token is stolen, it becomes useless after 15 minutes:

```java
.setExpiration(new Date(System.currentTimeMillis() + expirationMs))
```

**4. Generic Error Messages**

The login endpoint never reveals whether a username exists or not. Both wrong username and wrong password return the same message, preventing attackers from enumerating valid accounts:

```java
return ResponseEntity.status(401)
    .body(Map.of("error", "Invalid credentials."));
```

**5. Stateless Sessions**

The application uses stateless JWT-based authentication instead of server-side sessions, meaning there are no session cookies that can be stolen or hijacked:

```java
.sessionManagement(s ->
    s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
```

---

## Threat 2: SQL Injection Attack

### The Attack

A vulnerable web application may construct SQL queries by directly concatenating user input:

```java
// Vulnerable code ❌
String query = "SELECT * FROM users WHERE username = '" + username + "'";
```

An attacker could enter `' OR '1'='1` as the username, which would bypass authentication entirely and potentially expose the entire database.

### Mitigation Implemented: JPA Parameterized Queries

Spring Data JPA automatically generates parameterized queries, meaning user input is never directly concatenated into SQL. The database driver treats input as pure data, not executable SQL:

```java
// Safe code ✅
Optional<User> findByUsername(String username);
```

JPA generates the equivalent of:
```sql
SELECT * FROM users WHERE username = ?
```

The `?` placeholder ensures that even if an attacker enters malicious SQL, it is treated as a literal string value and never executed.

**Additional Input Validation**

All user input is validated before it reaches the database layer. The `@Pattern` annotation restricts usernames to alphanumeric characters only, blocking special characters used in SQL injection:

```java
@Pattern(regexp = "^[a-zA-Z0-9_]+$", message = "Alphanumeric only")
String username
```

---

## Spring Security Configuration

Spring Security was configured to protect all routes by default, with only the authentication endpoints publicly accessible:

```java
.authorizeHttpRequests(auth -> auth
    .requestMatchers("/api/auth/**").permitAll()
    .anyRequest().authenticated()
)
```

The JWT filter intercepts every request and validates the token before allowing access to protected resources:

```java
.addFilterBefore(jwtAuthFilter,
    UsernamePasswordAuthenticationFilter.class)
```

---

## API Endpoints

| Method | Endpoint | Access | Description |
|--------|----------|--------|-------------|
| POST | `/api/auth/register` | Public | Register a new user |
| POST | `/api/auth/login` | Public | Login and receive JWT token |
| GET | `/api/auth/secure-data` | Protected | Access protected data with valid JWT |

---

## Testing with Postman

**Register:**
```
POST https://localhost:8443/api/auth/register
Body (JSON): { "username": "minh", "password": "password123" }
```

**Login:**
```
POST https://localhost:8443/api/auth/login
Body (JSON): { "username": "minh", "password": "password123" }
Response:    { "token": "eyJhbGci..." }
```

**Access Protected Route:**
```
GET https://localhost:8443/api/auth/secure-data
Header: Authorization: Bearer eyJhbGci...
```

**Access Without Token (expected 401):**
```
GET https://localhost:8443/api/auth/secure-data
Response: 401 Unauthorized
```

---

## Testing Results

| Test | Endpoint | Expected | Result |
|------|----------|----------|--------|
| Register user | `POST /api/auth/register` | 200 Registered successfully | ✅ Pass |
| Login | `POST /api/auth/login` | 200 JWT token returned | ✅ Pass |
| Access with valid token | `GET /api/auth/secure-data` | 200 Protected data returned | ✅ Pass |
| Access without token | `GET /api/auth/secure-data` | 401 Unauthorized | ✅ Pass |

---

## Security Summary

| Threat | Mitigation | Implementation |
|--------|------------|----------------|
| Phishing / credential theft | HTTPS encryption | PKCS12 keystore, TLS on port 8443 |
| Phishing / credential theft | BCrypt hashing | Cost factor 12, never plain text |
| Phishing / credential theft | Short-lived JWT | 15-minute token expiry |
| Phishing / credential theft | Generic error messages | No username enumeration possible |
| SQL Injection | JPA parameterized queries | Input never concatenated into SQL |
| SQL Injection | Input validation | `@Pattern` blocks special characters |
| Session hijacking | Stateless sessions | No server-side session cookies |

---

## Conclusion

The implemented solution addresses both security threats effectively. HTTPS encryption and JWT authentication protect against credential theft through phishing attacks, while JPA parameterized queries and input validation prevent SQL injection attacks. Together these measures ensure that the web application is accessible securely over HTTPS while protecting both user credentials and the underlying database.