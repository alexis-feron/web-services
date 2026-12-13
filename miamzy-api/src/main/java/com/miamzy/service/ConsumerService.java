package com.miamzy.service;

import com.miamzy.enumeration.Role;
import com.miamzy.exception.ConflictException;
import com.miamzy.exception.ResourceNotFoundException;
import com.miamzy.mapper.DtoMapper;
import com.miamzy.model.dto.ConsumerDTO;
import com.miamzy.model.dto.request.ConsumerCreateRequest;
import com.miamzy.model.dto.request.ConsumerUpdateRequest;
import com.miamzy.model.entity.Consumer;
import com.miamzy.model.entity.User;
import com.miamzy.repository.ConsumerRepository;
import com.miamzy.repository.OrderRepository;
import com.miamzy.repository.UserRepository;
import com.miamzy.security.CurrentUser;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class ConsumerService {

    private final ConsumerRepository consumers;
    private final UserRepository users;
    private final OrderRepository orders;
    private final PasswordEncoder passwordEncoder;

    public ConsumerService(ConsumerRepository consumers, UserRepository users, OrderRepository orders,
                           PasswordEncoder passwordEncoder) {
        this.consumers = consumers;
        this.users = users;
        this.orders = orders;
        this.passwordEncoder = passwordEncoder;
    }

    /**
     * Inscription publique : crée le compte <b>toujours</b> avec le rôle CLIENT. Le corps de la requête n'a pas de
     * champ rôle ; un champ « role » envoyé quand même est ignoré.
     */
    @Transactional
    public ConsumerDTO create(ConsumerCreateRequest request) {
        String email = Passwords.normalizeEmail(request.email());
        Passwords.requireBcryptCompatible(request.password());
        if (users.existsByEmail(email)) {
            throw new ConflictException("Un compte existe déjà avec cet email");
        }
        User account = users.save(new User(email, passwordEncoder.encode(request.password()), Role.CLIENT));

        Consumer consumer = new Consumer();
        consumer.setUser(account);
        consumer.setFirstname(request.firstname().trim());
        consumer.setLastname(request.lastname().trim());
        consumer.setAddress(request.address());
        consumer.setPhone(request.phone());
        return DtoMapper.toDto(consumers.save(consumer));
    }

    @Transactional(readOnly = true)
    public ConsumerDTO get(UUID id, CurrentUser me) {
        return DtoMapper.toDto(findVisible(id, me));
    }

    @Transactional
    public ConsumerDTO update(UUID id, ConsumerUpdateRequest request, CurrentUser me) {
        Consumer consumer = findVisible(id, me);
        if (request.firstname() != null) consumer.setFirstname(request.firstname().trim());
        if (request.lastname() != null) consumer.setLastname(request.lastname().trim());
        if (request.address() != null) consumer.setAddress(request.address());
        if (request.phone() != null) consumer.setPhone(request.phone());
        return DtoMapper.toDto(consumer);
    }

    /** Supprime le profil et le compte (plus de connexion possible). */
    @Transactional
    public void delete(UUID id, CurrentUser me) {
        Consumer consumer = findVisible(id, me);
        if (orders.existsByConsumer_Id(id)) {
            throw new ConflictException("Ce consommateur a des commandes : son compte ne peut pas être supprimé");
        }
        consumers.delete(consumer);
        users.deleteById(id);
    }

    /**
     * Un client ne voit que son propre profil, l'admin tous. Le profil d'un autre donne la <b>même</b> réponse
     * qu'un profil inexistant (404) : on ne confirme pas qu'un identifiant correspond à un compte.
     */
    private Consumer findVisible(UUID id, CurrentUser me) {
        if (!me.isAdmin() && !id.equals(me.id())) {
            throw new ResourceNotFoundException("Consommateur", id);
        }
        return consumers.findById(id).orElseThrow(() -> new ResourceNotFoundException("Consommateur", id));
    }
}
