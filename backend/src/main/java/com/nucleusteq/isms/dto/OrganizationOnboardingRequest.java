package com.nucleusteq.isms.dto;
import com.nucleusteq.isms.enums.PlanType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;
@Data
public class OrganizationOnboardingRequest {
    @NotNull(message = "Organization details are required")
    @Valid
    private OrganizationDetails organization;

    @NotNull(message = "Address details are required")
    @Valid
    private AddressDetails address;

    @NotNull(message = "Contact details are required")
    @Valid
    private ContactDetails contact;

    @NotNull(message = "Admin details are required")
    @Valid
    private AdminDetails admin;

    // Organization Details
    @Data
    public static class OrganizationDetails {
        @NotBlank(message = "Organization name is required")
        @Size(max = 255, message = "Organization name cannot exceed 255 characters")
        private String name;

        @NotNull(message = "Plan type is required")
        private PlanType planType;
    }

    // Organization Address
    @Data
    public static class AddressDetails {
        @NotBlank(message = "Address line is required")
        @Size(max = 255, message = "Address line cannot exceed 255 characters")
        private String addressLine;

        @NotBlank(message = "City is required")
        @Size(max = 100, message = "City cannot exceed 100 characters")
        private String city;

        @Size(max = 100, message = "State cannot exceed 100 characters")
        private String state;

        @NotBlank(message = "Country is required")
        @Size(max = 100, message = "Country cannot exceed 100 characters")
        private String country;

        @Pattern(
                regexp = "^[A-Za-z0-9\\s-]{0,20}$",
                message = "ZIP/PIN code can contain only letters, numbers, spaces and hyphens"
        )
        private String zipPinCode;
    }

    // Point of Contact (POC)
    @Data
    public static class ContactDetails {
        @NotBlank(message = "Contact name is required")
        @Size(max = 200, message = "Contact name cannot exceed 200 characters")
        @Pattern(
                regexp = "^[\\p{L}\\p{M} .'-]+$",
                message = "Contact name contains invalid characters"
        )
        private String name;

        @Email(message = "Please provide a valid contact email")
        @Size(max = 255, message = "Contact email cannot exceed 255 characters")
        private String email;

        @Pattern(
                regexp = "^[0-9+()\\-\\s]{0,30}$",
                message = "Contact phone number contains invalid characters"
        )
        private String phone;
    }
    
    // Organization Admin Details
    @Data
    public static class AdminDetails {
        @NotBlank(message = "Admin first name is required")
        @Size(max = 100, message = "First name cannot exceed 100 characters")
        @Pattern(
                regexp = "^[\\p{L}\\p{M} .'-]+$",
                message = "First name contains invalid characters"
        )
        private String firstName;
        @Size(max = 100, message = "Middle name cannot exceed 100 characters")
        @Pattern(
                regexp = "^[\\p{L}\\p{M} .'-]*$",
                message = "Middle name contains invalid characters"
        )
        private String middleName;
        @NotBlank(message = "Admin last name is required")
        @Size(max = 100, message = "Last name cannot exceed 100 characters")
        @Pattern(
                regexp = "^[\\p{L}\\p{M} .'-]+$",
                message = "Last name contains invalid characters"
        )
        private String lastName;
        @NotBlank(message = "Admin email is required")
        @Email(message = "Please provide a valid admin email")
        @Size(max = 255, message = "Admin email cannot exceed 255 characters")
        @Pattern(
                regexp = "^\\S+$",
                message = "Admin email cannot contain spaces"
        )
        private String email;
        @NotBlank(message = "Admin password is required")
        @Size(
                min = 8,
                max = 72,
                message = "Password must be between 8 and 72 characters"
        )
        @Pattern(
                regexp = "^\\S+$",
                message = "Password cannot contain spaces"
        )
        private String password;
    }
}