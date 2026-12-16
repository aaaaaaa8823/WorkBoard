package com.kind.backend.service.impl;

import com.kind.backend.dto.request.ChangePasswordRequest;
import com.kind.backend.dto.request.CreateUserRequest;
import com.kind.backend.dto.request.UpdateUserRequest;
import com.kind.backend.dto.response.UpdateProfileResponse;
import com.kind.backend.dto.response.UserResponse;
import com.kind.backend.model.User;
import com.kind.backend.repository.UserRepository;
import com.kind.backend.service.RecognitionService;
import com.kind.backend.security.JwtService;
import com.kind.backend.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.UUID;

/**
 * Реализация {@link UserService}
 */
@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public List<UserResponse> getAll() {
        return userRepository.findAll().stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    public UserResponse getById(Long id){
        User user = userRepository.findById(id).orElseThrow(() ->
                new RuntimeException("Not found" + id));
        return toResponse(user);
    }

    @Override
    @Transactional
    public UserResponse create(CreateUserRequest request){
        if(userRepository.existsByEmail(request.getEmail())) {
            throw new RuntimeException("Email already exist");
        }

        User user = new User();
        user.setUsername(request.getUsername());
        user.setEmail(request.getEmail());
        user.setPasswordHash(request.getPassword());
        user.setRole(request.getRole() != null ? request.getRole(): "user");
        user.setActive(true);

        User saved = userRepository.save(user);
        return toResponse(saved);
    }

    @Transactional
    public UserResponse update(Long id, UpdateUserRequest request){
        User user = userRepository.findById(id).orElseThrow(() -> new RuntimeException("Not found" + id));
        if (request.getUsername() != null && !request.getUsername().isBlank()) {
            user.setUsername(request.getUsername());
        }
        if (request.getEmail() != null && !request.getEmail().isBlank()) {
            user.setEmail(request.getEmail());
        }

        return toResponse(userRepository.save(user));
    }

    @Transactional
    public void delete(Long id){
        if(!userRepository.existsById(id)) {
            throw new RuntimeException("Not found" + id);
        }
        userRepository.deleteById(id);
    }

    private UserResponse toResponse(User user){
        UserResponse dto = new UserResponse();
        dto.setId(user.getId());
        dto.setUsername(user.getUsername());
        dto.setEmail(user.getEmail());
        dto.setRole(user.getRole());
        dto.setActive(user.isActive());
        dto.setAvatarPath(user.getAvatarPath());

        if (user.getDepartment() != null) {
            dto.setDepartmentName(user.getDepartment().getName());
        } else {
            dto.setDepartmentName(null);
        }

        return dto;
    }

    @Override
    @Transactional
    public void changePassword(ChangePasswordRequest request) {
        String email = SecurityContextHolder.getContext()
                .getAuthentication()
                .getName();

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));

        if (!passwordEncoder.matches(request.getCurrentPassword(), user.getPasswordHash())) {
            throw new RuntimeException("Current password is incorrect");
        }

        if (request.getCurrentPassword().equals(request.getNewPassword())) {
            throw new RuntimeException("New password must be different");
        }

        user.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);
    }

    @Override
    @Transactional
    public UpdateProfileResponse updateProfile(UpdateUserRequest request) {
        String emailFromToken = SecurityContextHolder.getContext()
                .getAuthentication()
                .getName();

        User user = userRepository.findByEmail(emailFromToken)
                .orElseThrow(() -> new RuntimeException("User not found"));

        if (request.getUsername() != null && !request.getUsername().isBlank()) {
            user.setUsername(request.getUsername().trim());
        }

        if (request.getEmail() != null && !request.getEmail().isBlank()) {
            String newEmail = request.getEmail().trim();
            if (!newEmail.equalsIgnoreCase(user.getEmail())) {
                if (userRepository.existsByEmail(newEmail)) {
                    throw new RuntimeException("Email already in use");
                }
                user.setEmail(newEmail);
            }
        }

        userRepository.save(user);
        String token = jwtService.generateToken(user.getEmail());

        return new UpdateProfileResponse(toResponse(user), token, "Bearer");
    }

    @Value("${app.upload.avatars-dir:uploads/avatars}")
    private String avatarsDir;

    private User currentUser(){
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));
    }

    @Override
    @Transactional
    public UserResponse uploadAvatar(MultipartFile file){
        if(file == null || file.isEmpty()){
            throw new RuntimeException("File is Empty");
        }

        String contentType = file.getContentType();

        if (contentType == null || !(
                contentType.equals("image/jpeg")
                        || contentType.equals("image/png")
                        || contentType.equals("image/webp"))) {
            throw new RuntimeException("Only JPEG, PNG, WEBP allowed");
        }

        User user = currentUser();

        try{
            Path dir = Path.of(avatarsDir);
            Files.createDirectories(dir);

            if (user.getAvatarPath() != null && !user.getAvatarPath().isBlank()) {
                Path old = Path.of(user.getAvatarPath());
                Files.deleteIfExists(old);
            }

            String original = file.getOriginalFilename();
            String ext = "";
            if (original != null && original.contains(".")) {
                ext = original.substring(original.lastIndexOf('.'));
            }
            String storedName = user.getId() + "_" + UUID.randomUUID() + ext;
            Path target = dir.resolve(storedName);

            Files.copy(file.getInputStream(), target, StandardCopyOption.REPLACE_EXISTING);

            String relativePath = avatarsDir + "/" + storedName;
            user.setAvatarPath(relativePath.replace("\\", "/"));
            userRepository.save(user);

            return toResponse(user);
        } catch (IOException e) {
            throw new RuntimeException("Failed to save avatar", e);
        }
        }

    @Override
    @Transactional
    public void deleteAvatar() {
        User user = currentUser();
        if (user.getAvatarPath() == null || user.getAvatarPath().isBlank()) {
            return;
        }
        try {
            Files.deleteIfExists(Path.of(user.getAvatarPath()));
        } catch (IOException e) {
        }
        user.setAvatarPath(null);
        userRepository.save(user);
    }
}
