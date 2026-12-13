package com.miamzy.service;

import com.miamzy.enumeration.Role;
import com.miamzy.exception.ConflictException;
import com.miamzy.exception.ForbiddenException;
import com.miamzy.exception.ResourceNotFoundException;
import com.miamzy.mapper.DtoMapper;
import com.miamzy.model.dto.CoursierDTO;
import com.miamzy.model.dto.request.CoursierCreateRequest;
import com.miamzy.model.dto.request.CoursierUpdateRequest;
import com.miamzy.model.entity.Coursier;
import com.miamzy.model.entity.User;
import com.miamzy.repository.CoursierRepository;
import com.miamzy.repository.OrderRepository;
import com.miamzy.repository.UserRepository;
import com.miamzy.security.CurrentUser;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class CoursierService {
    private final CoursierRepository coursiers;
    private final UserRepository users;
    private final OrderRepository orders;
    private final PasswordEncoder passwordEncoder;

    public CoursierService(CoursierRepository coursiers, UserRepository users, OrderRepository orders,
                           PasswordEncoder passwordEncoder) {
        this.coursiers = coursiers;
        this.users = users;
        this.orders = orders;
        this.passwordEncoder = passwordEncoder;
    }

    /** Réservé à l'admin (règle dans SecurityConfig) : un livreur est recruté, il ne s'inscrit pas seul. */
    @Transactional
    public CoursierDTO create(CoursierCreateRequest request) {
        String email = Passwords.normalizeEmail(request.email());
        Passwords.requireBcryptCompatible(request.password());
        if (users.existsByEmail(email)) {
            throw new ConflictException("Un compte existe déjà avec cet email");
        }
        User account = users.save(new User(email, passwordEncoder.encode(request.password()), Role.COURSIER));

        Coursier coursier = new Coursier();
        coursier.setUser(account);
        coursier.setFirstname(request.firstname().trim());
        coursier.setLastname(request.lastname().trim());
        coursier.setPhone(request.phone());
        return DtoMapper.toDto(coursiers.save(coursier));
    }

    /** Profil public d'un livreur (prénom, nom) : visible par tout utilisateur connecté (le client voit qui le livre). */
    @Transactional(readOnly = true)
    public CoursierDTO get(UUID id) {
        return DtoMapper.toDto(find(id));
    }

    /** Un livreur ne modifie que son propre profil ; l'admin tous. Le profil est visible : l'autre livreur reçoit 403. */
    @Transactional
    public CoursierDTO update(UUID id, CoursierUpdateRequest request, CurrentUser me) {
        Coursier coursier = find(id);
        if (!me.isAdmin() && !id.equals(me.id())) {
            throw new ForbiddenException("Un livreur ne peut modifier que son propre profil");
        }
        if (request.firstname() != null) coursier.setFirstname(request.firstname().trim());
        if (request.lastname() != null) coursier.setLastname(request.lastname().trim());
        if (request.phone() != null) coursier.setPhone(request.phone());
        return DtoMapper.toDto(coursier);
    }

    @Transactional
    public void delete(UUID id) {
        Coursier coursier = find(id);
        if (orders.existsByCoursier_Id(id)) {
            throw new ConflictException("Ce coursier a des commandes : son compte ne peut pas être supprimé");
        }
        coursiers.delete(coursier);
        users.deleteById(id);
    }

    private Coursier find(UUID id) {
        return coursiers.findById(id).orElseThrow(() -> new ResourceNotFoundException("Coursier", id));
    }
}
