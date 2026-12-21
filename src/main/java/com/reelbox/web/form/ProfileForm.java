package com.reelbox.web.form;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Personal details; also used by admins editing a user (with role and active). */
public class ProfileForm {
    @NotBlank(message = "Required") @Size(max = 60) private String firstName;
    @NotBlank(message = "Required") @Size(max = 60) private String lastName;
    @Size(max = 30) private String phone;
    @Size(max = 255) private String address;
    private String role;
    private boolean active = true;

    public String getFirstName() { return firstName; }
    public void setFirstName(String v) { firstName = v; }
    public String getLastName() { return lastName; }
    public void setLastName(String v) { lastName = v; }
    public String getPhone() { return phone; }
    public void setPhone(String v) { phone = v; }
    public String getAddress() { return address; }
    public void setAddress(String v) { address = v; }
    public String getRole() { return role; }
    public void setRole(String v) { role = v; }
    public boolean isActive() { return active; }
    public void setActive(boolean v) { active = v; }
}
