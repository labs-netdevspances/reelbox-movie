package com.reelbox.web.form;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class RegisterForm {
    @NotBlank(message = "Required") @Size(max = 60) private String firstName;
    @NotBlank(message = "Required") @Size(max = 60) private String lastName;
    @NotBlank(message = "Required") @Email(message = "Enter a valid email address") @Size(max = 120) private String email;
    @Size(max = 30) private String phone;
    @NotBlank(message = "Required") @Size(min = 8, max = 128, message = "At least 8 characters") private String password;
    @NotBlank(message = "Required") private String confirm;

    public String getFirstName() { return firstName; }
    public void setFirstName(String v) { firstName = v; }
    public String getLastName() { return lastName; }
    public void setLastName(String v) { lastName = v; }
    public String getEmail() { return email; }
    public void setEmail(String v) { email = v; }
    public String getPhone() { return phone; }
    public void setPhone(String v) { phone = v; }
    public String getPassword() { return password; }
    public void setPassword(String v) { password = v; }
    public String getConfirm() { return confirm; }
    public void setConfirm(String v) { confirm = v; }
}
