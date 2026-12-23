package in.yashNayan.Bilingsoftware.controller;

import in.yashNayan.Bilingsoftware.dto.AuthRequest;
import in.yashNayan.Bilingsoftware.dto.AuthResponse;
import in.yashNayan.Bilingsoftware.service.UserService;
import in.yashNayan.Bilingsoftware.service.impl.AppUserDetailsService;
import in.yashNayan.Bilingsoftware.util.JwtUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController @RequiredArgsConstructor
public class AuthController {
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final AppUserDetailsService appUserDetailsService;
    private final UserService userService;
    private final JwtUtil jwtUtil;
    @PostMapping("/login")
    public AuthResponse login(@RequestBody AuthRequest request) {
        authenticationManager.authenticate(new UsernamePasswordAuthenticationToken(request.getEmail(), request.getPassword()));
        UserDetails userDetails = appUserDetailsService.loadUserByUsername(request.getEmail());
        return new AuthResponse(request.getEmail(), jwtUtil.generateToken(userDetails), userService.getUserRole(request.getEmail()));
    }
    @PostMapping("/encode") public String encodePassword(@RequestBody Map<String,String> request) {
        String password = request.get("password");
        if (password == null || password.isBlank()) throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST, "Password is required");
        return passwordEncoder.encode(password);
    }
}
