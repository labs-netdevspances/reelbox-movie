package com.reelbox.web.form;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class PasswordForm {
    @NotBlank(message = "Required") private String currentPassword;
    @NotBlank(message = "Required") @Size(min = 8, max = 128, message = "At least 8 characters") private String newPassword;
    @NotBlank(message = "Required") private String confirm;

    public String getCurrentPassword() { return currentPassword; }
    public void setCurrentPassword(String v) { currentPassword = v; }
    public String getNewPassword() { return newPassword; }
    public void setNewPassword(String v) { newPassword = v; }
    public String getConfirm() { return confirm; }
    public void setConfirm(String v) { confirm = v; }
}
