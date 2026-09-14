package com.smartattendance.service;

import com.smartattendance.dto.InviteRequest;
import com.smartattendance.dto.InviteResponse;
import com.smartattendance.dto.LoginResponse;
import com.smartattendance.model.LecturerCourseAssignment;
import com.smartattendance.model.User;
import com.smartattendance.model.enums.UserRole;
import com.smartattendance.model.enums.UserStatus;
import com.smartattendance.repository.CourseRepository;
import com.smartattendance.repository.LecturerCourseAssignmentRepository;
import com.smartattendance.repository.UserRepository;
import com.smartattendance.security.JwtService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class InviteService {

    private final UserRepository userRepository;
    private final CourseRepository courseRepository;
    private final LecturerCourseAssignmentRepository assignmentRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    @Value("${checkin.base-url}")
    private String checkinBaseUrl;

    @Transactional
    public InviteResponse invite(InviteRequest request) {
        var course = courseRepository.findById(request.courseId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Course not found"));

        userRepository.findByEmail(request.email()).ifPresent(existing -> {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "A user with this email already exists");
        });

        String inviteToken = UUID.randomUUID().toString();

        User lecturer = User.builder()
                .name(request.name())
                .email(request.email())
                .role(UserRole.LECTURER)
                .status(UserStatus.INVITED)
                .inviteToken(inviteToken)
                .inviteExpiresAt(LocalDateTime.now().plusHours(48))
                .build();
        userRepository.save(lecturer);

        LecturerCourseAssignment assignment = LecturerCourseAssignment.builder()
                .lecturer(lecturer)
                .course(course)
                .build();
        assignmentRepository.save(assignment);

        return new InviteResponse(checkinBaseUrl + "/invite/" + inviteToken);
    }

    public User validateToken(String token) {
        User user = userRepository.findByInviteToken(token)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Invalid invite link"));

        if (!LocalDateTime.now().isBefore(user.getInviteExpiresAt())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invite link has expired");
        }

        return user;
    }

    @Transactional
    public LoginResponse acceptInvite(String token, String rawPassword) {
        User user = validateToken(token);

        user.setPasswordHash(passwordEncoder.encode(rawPassword));
        user.setStatus(UserStatus.ACTIVE);
        user.setInviteToken(null);
        user.setInviteExpiresAt(null);
        userRepository.save(user);

        String jwt = jwtService.generateToken(user);
        return new LoginResponse(jwt, user.getRole().name(), user.getName());
    }
}
