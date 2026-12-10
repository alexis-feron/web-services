package com.miamzy.service;

import com.miamzy.exception.ConflictException;
import com.miamzy.exception.ResourceNotFoundException;
import com.miamzy.mapper.DtoMapper;
import com.miamzy.model.dto.ConsumerDTO;
import com.miamzy.model.dto.request.ConsumerCreateRequest;
import com.miamzy.model.dto.request.ConsumerUpdateRequest;
import com.miamzy.model.entity.Consumer;
import com.miamzy.repository.ConsumerRepository;
import com.miamzy.repository.OrderRepository;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class ConsumerService {

    private final ConsumerRepository consumers;
    private final OrderRepository orders;
    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    public ConsumerService(ConsumerRepository consumers, OrderRepository orders) {
        this.consumers = consumers;
        this.orders = orders;
    }

    @Transactional
    public ConsumerDTO create(ConsumerCreateRequest request) {
        String email = request.email().trim().toLowerCase();
        if (consumers.existsByEmailIgnoreCase(email)) {
            throw new ConflictException("Un compte existe déjà avec cet email");
        }
        Consumer consumer = new Consumer();
        consumer.setFirstname(request.firstname().trim());
        consumer.setLastname(request.lastname().trim());
        consumer.setEmail(email);
        consumer.setPassword(passwordEncoder.encode(request.password()));
        consumer.setAddress(request.address());
        consumer.setPhone(request.phone());
        return DtoMapper.toDto(consumers.save(consumer));
    }

    @Transactional(readOnly = true)
    public ConsumerDTO get(UUID id) {
        return DtoMapper.toDto(find(id));
    }

    @Transactional
    public ConsumerDTO update(UUID id, ConsumerUpdateRequest request) {
        Consumer consumer = find(id);
        if (request.firstname() != null) consumer.setFirstname(request.firstname().trim());
        if (request.lastname() != null) consumer.setLastname(request.lastname().trim());
        if (request.address() != null) consumer.setAddress(request.address());
        if (request.phone() != null) consumer.setPhone(request.phone());
        return DtoMapper.toDto(consumer);
    }

    @Transactional
    public void delete(UUID id) {
        Consumer consumer = find(id);
        if (orders.existsByConsumer_Id(id)) {
            throw new ConflictException("Ce consommateur a des commandes : son compte ne peut pas être supprimé");
        }
        consumers.delete(consumer);
    }

    private Consumer find(UUID id) {
        return consumers.findById(id).orElseThrow(() -> new ResourceNotFoundException("Consommateur", id));
    }
}
