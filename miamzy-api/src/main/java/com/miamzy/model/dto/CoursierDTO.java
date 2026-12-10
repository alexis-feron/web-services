package com.miamzy.model.dto;

import java.util.UUID;

public class CoursierDTO {
    private UUID id;
    private String firstname;
    private String lastname;
    private String phone;
    private String email;

    public CoursierDTO() {}

    public CoursierDTO(UUID id, String firstname, String lastname, String phone,  String email) {
        this.id = id;
        this.firstname = firstname;
        this.lastname = lastname;
        this.phone = phone;
        this.email = email;
    }

    public String getLastname() { return lastname; }
    public void setLastname(String lastname) { this.lastname = lastname; }

    public String getPhone() {
        return phone;
    }
    public void setPhone(String phone) {
        this.phone = phone;
    }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id;}

    public String getFirstname() {
        return firstname;
    }
    public void setFirstname(String firstname) {
        this.firstname = firstname;
    }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

}