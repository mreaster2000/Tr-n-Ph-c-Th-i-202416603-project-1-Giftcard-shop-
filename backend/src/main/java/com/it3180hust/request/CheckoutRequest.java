package com.it3180hust.request;

import com.it3180hust.model.Address;

/**
 * Unified checkout request supporting both digital delivery fields
 * (recipientName, recipientEmail, recipientPhone, giftNote, couponCode)
 * and legacy Address fields for full backwards compatibility.
 */
public class CheckoutRequest {
    // Digital delivery fields (preferred for gift cards & vouchers)
    private String recipientName;
    private String recipientEmail;
    private String recipientPhone;
    private String giftNote;
    private String couponCode;

    // Legacy Address fields (optional, backward-compatible with older clients/tests)
    private String firstName;
    private String lastName;
    private String streetAddress;
    private String city;
    private String province;
    private String state;
    private String zipCode;
    private String mobile;

    public boolean hasLegacyAddress() {
        return notBlank(streetAddress) || notBlank(city);
    }

    public Address toAddressOrNull() {
        if (!hasLegacyAddress() && !notBlank(firstName) && !notBlank(lastName)) {
            return null;
        }
        Address addr = new Address();
        addr.setFirstName(notBlank(firstName) ? firstName.trim() : recipientName);
        addr.setLastName(notBlank(lastName) ? lastName.trim() : "");
        addr.setStreetAddress(notBlank(streetAddress) ? streetAddress.trim() : "Digital Delivery");
        addr.setCity(notBlank(city) ? city.trim() : "Online");
        addr.setProvince(notBlank(province) ? province.trim() : (notBlank(state) ? state.trim() : "Vietnam"));
        addr.setZipCode(notBlank(zipCode) ? zipCode.trim() : "000000");
        addr.setMobile(notBlank(mobile) ? mobile.trim() : recipientPhone);
        return addr;
    }

    public String resolvedRecipientName(String fallbackName) {
        if (notBlank(recipientName)) return recipientName.trim();
        String combined = ((firstName != null ? firstName : "") + " " + (lastName != null ? lastName : "")).trim();
        return !combined.isEmpty() ? combined : fallbackName;
    }

    public String resolvedRecipientPhone(String fallbackMobile) {
        if (notBlank(recipientPhone)) return recipientPhone.trim();
        if (notBlank(mobile)) return mobile.trim();
        return fallbackMobile;
    }

    private static boolean notBlank(String s) {
        return s != null && !s.isBlank();
    }

    public String getRecipientName() { return recipientName; }
    public void setRecipientName(String recipientName) { this.recipientName = recipientName; }
    public String getRecipientEmail() { return recipientEmail; }
    public void setRecipientEmail(String recipientEmail) { this.recipientEmail = recipientEmail; }
    public String getRecipientPhone() { return recipientPhone; }
    public void setRecipientPhone(String recipientPhone) { this.recipientPhone = recipientPhone; }
    public String getGiftNote() { return giftNote; }
    public void setGiftNote(String giftNote) { this.giftNote = giftNote; }
    public String getCouponCode() { return couponCode; }
    public void setCouponCode(String couponCode) { this.couponCode = couponCode; }
    public String getFirstName() { return firstName; }
    public void setFirstName(String firstName) { this.firstName = firstName; }
    public String getLastName() { return lastName; }
    public void setLastName(String lastName) { this.lastName = lastName; }
    public String getStreetAddress() { return streetAddress; }
    public void setStreetAddress(String streetAddress) { this.streetAddress = streetAddress; }
    public String getCity() { return city; }
    public void setCity(String city) { this.city = city; }
    public String getProvince() { return province; }
    public void setProvince(String province) { this.province = province; }
    public String getState() { return state; }
    public void setState(String state) { this.state = state; }
    public String getZipCode() { return zipCode; }
    public void setZipCode(String zipCode) { this.zipCode = zipCode; }
    public String getMobile() { return mobile; }
    public void setMobile(String mobile) { this.mobile = mobile; }
}
