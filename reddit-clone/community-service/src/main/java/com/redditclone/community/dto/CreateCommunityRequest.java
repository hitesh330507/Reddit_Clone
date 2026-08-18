package com.redditclone.community.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;

@Schema(description = "Create community request")
public record CreateCommunityRequest(
    @Schema(description = "Community name (unique)", example = "r/technology", minLength = 3, maxLength = 100)
    @NotBlank(message = "name is required")
    @Size(min = 3, max = 100)
    String name,

    @Schema(description = "Community description", example = "A place to discuss technology", maxLength = 500)
    @NotBlank(message = "description is required")
    @Size(max = 500)
    String description,

    @Schema(description = "Visibility (PUBLIC or PRIVATE)", example = "PUBLIC")
    String visibility,

    @Schema(description = "Initial community rules (optional)")
    List<CreateRuleRequest> rules
) {
    public CreateCommunityRequest(String name, String description, List<CreateRuleRequest> rules) {
        this(name, description, "PUBLIC", rules);
    }
}
