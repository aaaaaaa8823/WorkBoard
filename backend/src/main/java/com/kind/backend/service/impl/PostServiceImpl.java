package com.kind.backend.service.impl;

import com.kind.backend.dto.request.CreatePostRequest;
import com.kind.backend.dto.request.UpdatePostRequest;
import com.kind.backend.dto.response.PostResponse;
import com.kind.backend.model.Department;
import com.kind.backend.model.Post;
import com.kind.backend.model.User;
import com.kind.backend.repository.DepartmentRepository;
import com.kind.backend.repository.PostRepository;
import com.kind.backend.repository.UserRepository;
import com.kind.backend.service.PostService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class PostServiceImpl implements PostService {
    private static final Set<String>  DISCUSSION_TYPES = Set.of(
            "PROJECT", "QUESTION", "INFO", "ANNOUNCEMENT", "IDEA"
    );

    private static final Set<String>  TRAINING_TYPES = Set.of(
            "ONBOARDING", "INSTRUCTION"
    );

    private final PostRepository postRepository;
    private final UserRepository userRepository;
    private final DepartmentRepository departmentRepository;

    @Override
    @Transactional
    public PostResponse create(CreatePostRequest request){
        User author = currentUser();

        String space = request.getSpace() == null || request.getSpace().isBlank()
                ? "DISCUSSION"
                : request.getSpace().trim().toUpperCase();
        if (!Set.of("DISCUSSION", "TRAINING").contains(space)) {
            throw new RuntimeException("Invalid space: " + space);
        }

        if ("TRAINING".equals(space) && !isAdmin(author)) {
            throw new RuntimeException("Only admin can create training posts");
        }

        String type = request.getType().trim().toUpperCase();
        validateTypeForSpace(space, type);

        String publication = "PUBLISHED";
        if (request.getPublication() != null && !request.getPublication().isBlank()) {
            publication = request.getPublication().trim().toUpperCase();
        }
        if (!Set.of("DRAFT", "PUBLISHED").contains(publication)) {
            throw new RuntimeException("Invalid publication: " + publication);
        }
        Department department = null;
        if(request.getDepartmentId() != null){
            department = departmentRepository.findById(request.getDepartmentId())
                    .orElseThrow(() -> new RuntimeException("Department not found"));
        }

        Post post = new Post();
        post.setTitle(request.getTitle().trim());
        post.setBody(request.getBody().trim());
        post.setType(type);
        post.setSpace(space);
        post.setPublication(publication);
        post.setStatus("ACTIVE");
        post.setAuthor(author);
        post.setDepartment(department);
        post.setStatus("ACTIVE");

        return toResponse(postRepository.save(post));

    }

    private boolean isAdmin(User u) {
        return "ADMIN".equalsIgnoreCase(u.getRole()) || "admin".equalsIgnoreCase(u.getRole());
    }

    private void validateTypeForSpace(String space, String type) {
        if ("TRAINING".equals(space)) {
            if (!TRAINING_TYPES.contains(type)) {
                throw new RuntimeException("Invalid training type: " + type);
            }
        } else {
            if (!DISCUSSION_TYPES.contains(type)) {
                throw new RuntimeException("Invalid discussion type: " + type);
            }
        }
    }

    private PostResponse toResponse(Post p) {
        return new PostResponse(
                p.getId(),
                p.getTitle(),
                p.getBody(),
                p.getType(),
                p.getStatus(),
                p.getSpace(),
                p.getPublication(),
                p.getAuthor().getId(),
                p.getAuthor().getUsername(),
                p.getDepartment() != null ? p.getDepartment().getId() : null,
                p.getDepartment() != null ? p.getDepartment().getName() : null,
                p.getCreatedAt()
        );
    }

    private User currentUser() {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();

        return userRepository.findByEmail(email).orElseThrow(() -> new RuntimeException("User not found"));
    }

    @Override
    @Transactional(readOnly = true)
    public PostResponse getById(Long id){
        Post post = postRepository.findByIdAndStatus(id, "ACTIVE").orElseThrow(
                () -> new RuntimeException("Post not found")
        );

        return toResponse(post);
    }

    @Override
    @Transactional
    public PostResponse update(Long id, UpdatePostRequest request) {
        Post post = postRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Post not found"));

        assertCanModify(post);

        if (post.getStatus().equals("DELETED")) {
            throw new RuntimeException("Post is deleted");
        }

        if (request.getTitle() != null && !request.getTitle().isBlank()) {
            post.setTitle(request.getTitle().trim());
        }
        if (request.getBody() != null && !request.getBody().isBlank()) {
            post.setBody(request.getBody().trim());
        }
        if (request.getType() != null && !request.getType().isBlank()) {
            String type = request.getType().trim().toUpperCase();
            validateTypeForSpace(post.getSpace(), type);
            post.setType(type);
        }

        if (request.getDepartmentId() != null) {
            Department department = departmentRepository.findById(request.getDepartmentId())
                    .orElseThrow(() -> new RuntimeException("Department not found"));
            post.setDepartment(department);
        }

         if (Boolean.TRUE.equals(request.getClearDepartment())) {
             post.setDepartment(null);
         }

        if (request.getPublication() != null && !request.getPublication().isBlank()) {
            String pub = request.getPublication().trim().toUpperCase();
            if (!Set.of("DRAFT", "PUBLISHED").contains(pub)) {
                throw new RuntimeException("Invalid publication: " + pub);
            }
            post.setPublication(pub);
        }

        return toResponse(postRepository.save(post));
    }

    @Override
    @Transactional
    public PostResponse hide(Long id) {
        Post post = postRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Post not found"));
        if (!isAdmin(currentUser())) {
            throw new RuntimeException("Only admin can hide posts");
        }
        if ("DELETED".equals(post.getStatus())) {
            throw new RuntimeException("Post is deleted");
        }
        post.setStatus("HIDDEN");
        return toResponse(postRepository.save(post));
    }

    @Override
    @Transactional
    public void delete(Long id) {
        Post post = postRepository.findById(id).orElseThrow(() -> new RuntimeException("Post not found"));

        assertCanModify(post);

        post.setStatus("DELETED");
        postRepository.save(post);
    }

    @Override
    @Transactional
    public PostResponse restore(Long id) {
        Post post = postRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Post not found"));
        if (!isAdmin(currentUser())) {
            throw new RuntimeException("Only admin can restore posts");
        }
        if (!"HIDDEN".equals(post.getStatus())) {
            throw new RuntimeException("Only hidden posts can be restored");
        }
        post.setStatus("ACTIVE");
        return toResponse(postRepository.save(post));
    }

    private void assertCanModify(Post post) {
        User current = currentUser();
        boolean author = post.getAuthor().getId().equals(current.getId());
        boolean admin = "ADMIN".equalsIgnoreCase(current.getRole()) || "admin".equalsIgnoreCase(current.getRole());

        if (!author && !admin) {
            throw new RuntimeException("Not allowed to modify this post");
        }
    }

    public List<PostResponse> list(String space, Long departmentId, String type, String search) {
        String spaceFilter = (space == null || space.isBlank())
                ? "DISCUSSION"
                : space.trim().toUpperCase();
        String typeFilter = (type == null || type.isBlank()) ? null : type.trim().toUpperCase();
        String searchFilter = (search == null || search.isBlank()) ? null : search.trim();

        return postRepository
                .findFeed(spaceFilter, departmentId, typeFilter, searchFilter)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<PostResponse> getRecent(int limit) {
        int n = limit <= 0 ? 10 : Math.min(limit, 20);

        return postRepository.findTop10ByStatusOrderByCreatedAtDesc("ACTIVE").stream().limit(n).map(this::toResponse).toList();
    }

}
