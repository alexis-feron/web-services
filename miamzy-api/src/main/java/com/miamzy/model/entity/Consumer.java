package com.miamzy.model.entity;

import jakarta.persistence.*;
import java.util.UUID;

@Entity
@Table(name = "consumers")
public class Consumer {

    /** Même identifiant que le compte ({@link User}) : le profil et le compte vont ensemble. */
    @Id
    private UUID id;

    /** Le compte (email, empreinte du mot de passe, rôle). Les identifiants de connexion ne sont plus ici. */
    @MapsId
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id")
    private User user;

    @Column(nullable = false)
    private String firstname;

    @Column(nullable = false)
    private String lastname;

    private String address;
    private String phone;

    public Consumer() {}

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public String getFirstname() { return firstname; }
    public void setFirstname(String firstname) { this.firstname = firstname; }

    public String getLastname() { return lastname; }
    public void setLastname(String lastname) { this.lastname = lastname; }

    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }

    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
}