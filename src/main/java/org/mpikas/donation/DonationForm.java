
package org.mpikas.donation;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public class DonationForm {

    @NotBlank(message = "Full name is required.")
    @Size(max = 150)
    private String fullName;

    @NotBlank(message = "Email is required.")
    @Email(message = "Enter a valid email address.")
    @Size(max = 254)
    private String email;

    @NotBlank(message = "Phone number is required.")
    @Pattern(regexp = "[0-9]{10}",
            message = "Enter a valid 10-digit phone number.")
    private String phone;

    @NotBlank(message = "Address is required.")
    @Size(max = 300)
    private String address;

    @NotBlank(message = "PIN code is required.")
    @Pattern(regexp = "[0-9]{6}",
            message = "Enter a valid 6-digit PIN code.")
    private String pincode;

    @NotBlank(message = "City is required.")
    private String city;

    @NotBlank(message = "State is required.")
    private String state;

    @NotNull(message = "Donation amount is required.")
    private Long amount;

    @Pattern(regexp = "^$|^[A-Za-z]{5}[0-9]{4}[A-Za-z]$",
            message = "Enter a valid PAN, such as ABCDE1234F.")
    private String pan;

    private boolean termsAccepted;

    @AssertTrue(message = "You must accept the trust's Terms and Conditions before donating.")
    public boolean isTermsAccepted() {
        return termsAccepted;
    }

    public void setTermsAccepted(boolean termsAccepted) {
        this.termsAccepted = termsAccepted;
    }

    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }

    public String getPincode() { return pincode; }
    public void setPincode(String pincode) { this.pincode = pincode; }

    public String getCity() { return city; }
    public void setCity(String city) { this.city = city; }

    public String getState() { return state; }
    public void setState(String state) { this.state = state; }

    public Long getAmount() { return amount; }
    public void setAmount(Long amount) { this.amount = amount; }

    public String getPan() { return pan; }
    public void setPan(String pan) { this.pan = pan; }
}
