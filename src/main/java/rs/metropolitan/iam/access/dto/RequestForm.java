package rs.metropolitan.iam.access.dto;

import jakarta.validation.constraints.*;

public class RequestForm {
    @NotNull @Positive private Long resourceId;
    @NotBlank @Size(max = 2000) private String justification;
    public Long getResourceId() { return resourceId; }
    public void setResourceId(Long resourceId) { this.resourceId = resourceId; }
    public String getJustification() { return justification; }
    public void setJustification(String justification) { this.justification = justification; }
}
