package com.miamzy.service;

import com.miamzy.exception.ConflictException;
import com.miamzy.exception.ResourceNotFoundException;
import com.miamzy.mapper.DtoMapper;
import com.miamzy.model.dto.CoursierDTO;
import com.miamzy.model.dto.request.CoursierCreateRequest;
import com.miamzy.model.dto.request.CoursierUpdateRequest;
import com.miamzy.model.entity.Coursier;
import com.miamzy.repository.CoursierRepository;
import com.miamzy.repository.OrderRepository;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class CoursierService {
    private final CoursierRepository coursiers;
    private final OrderRepository orders;
    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    public CoursierService(CoursierRepository coursiers, OrderRepository orders) {
        this.coursiers = coursiers;
        this.orders = orders;
    }

    @Transactional
    public CoursierDTO create(CoursierCreateRequest request) {
        String email = request.email().trim().toLowerCase();
        if (coursiers.existsByEmailIgnoreCase(email)) {
            throw new ConflictException("Un compte existe déjà avec cet email");
        }
        Coursier coursier = new Coursier();
        coursier.setFirstname(request.firstname().trim());
        coursier.setLastname(request.lastname().trim());
        coursier.setEmail(email);
        coursier.setPassword(passwordEncoder.encode(request.password()));
        coursier.setPhone(request.phone());
        return DtoMapper.toDto(coursiers.save(coursier));
    }

    @Transactional(readOnly = true)
    public CoursierDTO get(UUID id) {
        return DtoMapper.toDto(find(id));
    }

    @Transactional
    public CoursierDTO update(UUID id, CoursierUpdateRequest request) {
        Coursier coursier = find(id);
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
    }

    private Coursier find(UUID id) {
        return coursiers.findById(id).orElseThrow(() -> new ResourceNotFoundException("Coursier", id));
    }
}
