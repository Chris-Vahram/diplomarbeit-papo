package at.papo.partnerportal.partner;

import at.papo.partnerportal.business.BusinessTaxIdentifierRequest;
import at.papo.partnerportal.common.AddressRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

// Company-side create/edit — full record incl. commissionPercent and active
// (never exposed on the partner self-edit path, see PartnerContactRequest / FR-08).
public class PartnerRequest {
    @NotBlank(message = "Partnernummer ist erforderlich.")
    private String partnerNumber;
    @Size(max = 255, message = "Firmenname darf höchstens 255 Zeichen lang sein.")
    private String companyName;

    private String salutation;

    @Size(max = 50, message = "Titel darf höchstens 50 Zeichen lang sein.")
    private String titlePrefix;

    @NotBlank(message = "Vorname ist erforderlich.")
    @Size(max = 255, message = "Vorname darf höchstens 255 Zeichen lang sein.")
    private String firstName;

    @NotBlank(message = "Nachname ist erforderlich.")
    @Size(max = 255, message = "Nachname darf höchstens 255 Zeichen lang sein.")
    private String lastName;

    @Size(max = 50, message = "Titel darf höchstens 50 Zeichen lang sein.")
    private String titleSuffix;
    @NotNull(message = "Adresse ist erforderlich.")
    @Valid
    private AddressRequest address;
    @Email(message = "E-Mail-Adresse ist ungültig.") @Size(max = 254, message = "E-Mail-Adresse ist zu lang.")
    private String email;
    private String phone;
    @NotNull(message = "Provision ist erforderlich.")
    @DecimalMin(value = "0.0", message = "Provision darf nicht negativ sein.")
    @DecimalMax(value = "100.0", message = "Provision darf 100% nicht überschreiten.")
    private BigDecimal commissionPercent;
    @Valid
    private BusinessTaxIdentifierRequest taxIdentifier;
    @Size(max = 4000, message = "Interne Notiz darf höchstens 4.000 Zeichen enthalten.")
    private String internalNote;
    private Boolean active;
    private boolean internalNoteProvided;

    public PartnerRequest() {
    }

    public String partnerNumber() {
        return partnerNumber;
    }

    public String companyName() {
        return companyName;
    }

    public String salutation() {
        return salutation;
    }

    public String titlePrefix() {
        return titlePrefix;
    }

    public String firstName() {
        return firstName;
    }

    public String lastName() {
        return lastName;
    }

    public String titleSuffix() {
        return titleSuffix;
    }

    public AddressRequest address() {
        return address;
    }

    public String email() {
        return email;
    }

    public String phone() {
        return phone;
    }

    public BigDecimal commissionPercent() {
        return commissionPercent;
    }

    public BusinessTaxIdentifierRequest taxIdentifier() {
        return taxIdentifier;
    }

    public String internalNote() {
        return internalNote;
    }

    public boolean internalNoteProvided() {
        return internalNoteProvided;
    }

    public Boolean active() {
        return active;
    }

    public void setPartnerNumber(String partnerNumber) {
        this.partnerNumber = partnerNumber;
    }

    public void setCompanyName(String companyName) {
        this.companyName = companyName;
    }

    public void setSalutation(String salutation) {
        this.salutation = salutation;
    }

    public void setTitlePrefix(String titlePrefix) {
        this.titlePrefix = titlePrefix;
    }

    public void setFirstName(String firstName) {
        this.firstName = firstName;
    }

    public void setLastName(String lastName) {
        this.lastName = lastName;
    }

    public void setTitleSuffix(String titleSuffix) {
        this.titleSuffix = titleSuffix;
    }

    public void setAddress(AddressRequest address) {
        this.address = address;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public void setCommissionPercent(BigDecimal commissionPercent) {
        this.commissionPercent = commissionPercent;
    }

    public void setTaxIdentifier(BusinessTaxIdentifierRequest taxIdentifier) {
        this.taxIdentifier = taxIdentifier;
    }

    public void setInternalNote(String internalNote) {
        this.internalNoteProvided = true;
        this.internalNote = internalNote;
    }

    public void setActive(Boolean active) {
        this.active = active;
    }
}
