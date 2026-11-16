package com.wongsakronDBD.ChangeRequest.controllers;


import com.wongsakronDBD.ChangeRequest.domain.dtos.LoginRequest;
import com.wongsakronDBD.ChangeRequest.domain.dtos.RegisterRequest;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.Role;
import com.wongsakronDBD.ChangeRequest.services.JwtService;
import com.wongsakronDBD.ChangeRequest.services.UserService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/auth")
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final UserDetailsService userDetailsService;
    private final UserService userService;

    public AuthController(AuthenticationManager authenticationManager, JwtService jwtService,
                          UserDetailsService userDetailsService, UserService userService) {
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.userDetailsService = userDetailsService;
        this.userService = userService;
    }

    /**
     * สมัครสมาชิกสาธารณะ — ปลอดภัยโดย:
     * - ถ้ายังไม่มีผู้ใช้ในระบบเลย (bootstrap) อนุญาตให้สร้างผู้ใช้คนแรกตามบทบาทที่ขอ
     * - ถ้ามีผู้ใช้อยู่แล้ว บังคับบทบาทเป็น REQUESTER เท่านั้น (ผู้ดูแลต้องสร้างบัญชีอื่นผ่าน POST /users)
     */
    @PostMapping("/register")
    public ResponseEntity<?> register(@RequestBody RegisterRequest request) {
        List<Role> roles = userService.isBootstrap() ? request.getRoles() : List.of(Role.REQUESTER);
        userService.create(request, roles);
        return ResponseEntity.ok(Map.of("message", "User registered"));
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody LoginRequest request) {
        try {
            authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(request.getUsername(), request.getPassword())
            );
        } catch (DisabledException ex) {
            return ResponseEntity.status(403).body(Map.of("message", "บัญชีนี้ถูกปิดใช้งาน กรุณาติดต่อผู้ดูแลระบบ"));
        } catch (AuthenticationException ex) {
            return ResponseEntity.status(401).body(Map.of("message", "ชื่อผู้ใช้หรือรหัสผ่านไม่ถูกต้อง"));
        }

        UserDetails userDetails = userDetailsService.loadUserByUsername(request.getUsername());
        String token = jwtService.generateToken(userDetails);
        return ResponseEntity.ok(Map.of("token", token));
    }
}
