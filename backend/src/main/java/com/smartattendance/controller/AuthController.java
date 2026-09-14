package com.smartattendance.controller;

import com.smartattendance.dto.AcceptInviteInfoResponse;
import com.smartattendance.dto.AcceptInviteRequest;
import com.smartattendance.dto.LoginRequest;
import com.smartattendance.dto.LoginResponse;
import com.smartattendance.service.AuthService;
import com.smartattendance.service.InviteService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final InviteService inviteService;

    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    @GetMapping("/invite/{token}")
    public AcceptInviteInfoResponse getInviteInfo(@PathVariable String token) {
        var user = inviteService.validateToken(token);
        return new AcceptInviteInfoResponse(user.getName(), user.getEmail());
    }

    @PostMapping("/invite/{token}/accept")
    public LoginResponse acceptInvite(@PathVariable String token,
                                      @Valid @RequestBody AcceptInviteRequest request) {
        return inviteService.acceptInvite(token, request.password());
    }
}
