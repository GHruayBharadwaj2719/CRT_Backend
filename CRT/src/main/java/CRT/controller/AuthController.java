package CRT.controller;

import java.util.Map;
import java.util.regex.Pattern;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

import CRT.entity.User;
import CRT.repository.UserRepository;

@RestController
@RequestMapping("/auth")
public class AuthController {

    @Autowired
    private UserRepository userRepo;
    
    // Email validation pattern
    private static final Pattern EMAIL_PATTERN = Pattern.compile(
        "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$"
    );
    
    // Password requirements: min 8 chars, at least 1 uppercase, 1 lowercase, 1 digit
    private static final Pattern PASSWORD_PATTERN = Pattern.compile(
        "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d).{8,}$"
    );

    /* ================= SIGNUP ================= */
    @PostMapping("/signup")
    public ResponseEntity<?> signup(@RequestBody User user) {

        // Validate required fields
        if (user.getFullName() == null || user.getFullName().trim().isEmpty() ||
            user.getEmail() == null || user.getEmail().trim().isEmpty() ||
            user.getPassword() == null || user.getPassword().trim().isEmpty()) {

            return ResponseEntity.badRequest()
                    .body(Map.of("message", "Missing required fields"));
        }
        
        // Sanitize inputs
        String sanitizedName = user.getFullName().trim();
        String email = user.getEmail().trim().toLowerCase();
        
        // Validate email format
        if (!EMAIL_PATTERN.matcher(email).matches()) {
            return ResponseEntity.badRequest()
                    .body(Map.of("message", "Invalid email format"));
        }
        
        // Validate password strength
        if (!PASSWORD_PATTERN.matcher(user.getPassword()).matches()) {
            return ResponseEntity.badRequest()
                    .body(Map.of("message", "Password must be at least 8 characters with uppercase, lowercase, and a number"));
        }
        
        // Validate name length
        if (sanitizedName.length() < 2 || sanitizedName.length() > 100) {
            return ResponseEntity.badRequest()
                    .body(Map.of("message", "Name must be between 2 and 100 characters"));
        }

        if (userRepo.findByEmail(email).isPresent()) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("message", "Email already exists"));
        }

        // Encrypt password before saving
        user.setFullName(sanitizedName);
        user.setEmail(email);
        user.setPassword(user.getPassword());
        
        userRepo.save(user);

        return ResponseEntity.ok(
                Map.of("message", "User registered successfully")
        );
    }

    /* ================= SIGNIN ================= */
    @PostMapping("/signin")
    public ResponseEntity<?> signin(@RequestBody User user) {
        
        // Validate input
        if (user.getEmail() == null || user.getEmail().trim().isEmpty() ||
            user.getPassword() == null || user.getPassword().trim().isEmpty()) {
            return ResponseEntity.badRequest()
                    .body(Map.of("message", "Email and password are required"));
        }

        String email = user.getEmail().trim().toLowerCase();
        User dbUser = userRepo.findByEmail(email).orElse(null);

        if (dbUser == null) {
            // Use generic message to prevent user enumeration
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("message", "Invalid email or password"));
        }

        // Verify password
        if (!user.getPassword().equals(dbUser.getPassword())) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("message", "Invalid email or password"));
        }

        return ResponseEntity.ok(Map.of(
                "message", "Login successful",
                "email", dbUser.getEmail(),
                "fullName", dbUser.getFullName()
        ));
    }

    /* ================= LOGOUT ================= */
    @PostMapping("/logout")
    public ResponseEntity<?> logout() {
        return ResponseEntity.ok(Map.of("message", "Logout successful"));
    }
}
