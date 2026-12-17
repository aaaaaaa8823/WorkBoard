package com.kind.backend.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class CreatePostRequest {
    @NotBlank
    @Size(max = 200)
    private String title;

    @NotBlank
    @Size(max = 5000)
    private String body;

    @NotBlank
    @Size(max = 16)
    private String space;

    @NotBlank
    @Size(max = 16)
    private String publication;

    @NotBlank
    private String type;

    private Long departmentId;
}
