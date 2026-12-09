package rs.metropolitan.iam.resource.dto;

import jakarta.validation.constraints.*;

public class ResourceForm {
    @NotBlank @Size(max = 80)
    private String code;
    @NotBlank @Size(max = 160)
    private String name;
    @Size(max = 2000)
    private String description;

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
}
