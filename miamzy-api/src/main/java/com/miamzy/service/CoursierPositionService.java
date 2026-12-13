package com.miamzy.service;

import com.miamzy.enumeration.OrderStatus;
import com.miamzy.exception.ForbiddenException;
import com.miamzy.exception.ResourceNotFoundException;
import com.miamzy.model.dto.CoursierPositionDTO;
import com.miamzy.model.dto.request.PositionUpdateRequest;
import com.miamzy.repository.CoursierRepository;
import com.miamzy.repository.OrderRepository;
import com.miamzy.security.CurrentUser;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Position des livreurs : on ne garde que la dernière position de chaque livreur (en mémoire), et on la pousse
 * en temps réel aux clients abonnés (Server-Sent Events). La diffusion se fait sur des threads virtuels :
 * un client lent ou déconnecté ne ralentit ni le livreur qui envoie sa position, ni les autres clients.
 */
@Service
public class CoursierPositionService {

    static final Duration SUBSCRIPTION_TIMEOUT = Duration.ofMinutes(30);

    private final CoursierRepository coursiers;
    private final OrderRepository orders;
    private final Map<UUID, CoursierPositionDTO> lastPositions = new ConcurrentHashMap<>();
    private final Map<UUID, List<SseEmitter>> subscribers = new ConcurrentHashMap<>();
    private final ExecutorService broadcaster = Executors.newVirtualThreadPerTaskExecutor();

    public CoursierPositionService(CoursierRepository coursiers, OrderRepository orders) {
        this.coursiers = coursiers;
        this.orders = orders;
    }

    /** Remplace la position courante du livreur (PUT : on ne garde pas l'historique) et la diffuse aux abonnés. */
    public CoursierPositionDTO update(UUID coursierId, PositionUpdateRequest request, CurrentUser me) {
        requireCoursier(coursierId);
        if (!coursierId.equals(me.id())) {
            throw new ForbiddenException("Un livreur ne peut envoyer que sa propre position");
        }
        CoursierPositionDTO position = new CoursierPositionDTO(coursierId, request.latitude(), request.longitude(), Instant.now());
        lastPositions.put(coursierId, position);
        for (SseEmitter emitter : subscribers.getOrDefault(coursierId, List.of())) {
            broadcaster.execute(() -> send(coursierId, emitter, position));
        }
        return position;
    }

    public CoursierPositionDTO get(UUID coursierId, CurrentUser me) {
        requireVisible(coursierId, me);
        CoursierPositionDTO position = lastPositions.get(coursierId);
        if (position == null) {
            throw new ResourceNotFoundException("Position du coursier", coursierId);
        }
        return position;
    }

    /** Abonnement SSE : envoie tout de suite la dernière position connue, puis chaque nouvelle position. */
    public SseEmitter subscribe(UUID coursierId, CurrentUser me) {
        requireVisible(coursierId, me);
        SseEmitter emitter = new SseEmitter(SUBSCRIPTION_TIMEOUT.toMillis());
        subscribers.computeIfAbsent(coursierId, id -> new CopyOnWriteArrayList<>()).add(emitter);
        emitter.onCompletion(() -> unsubscribe(coursierId, emitter));
        emitter.onTimeout(() -> unsubscribe(coursierId, emitter));
        emitter.onError(error -> unsubscribe(coursierId, emitter));

        CoursierPositionDTO last = lastPositions.get(coursierId);
        if (last != null) {
            send(coursierId, emitter, last);
        }
        return emitter;
    }

    private void send(UUID coursierId, SseEmitter emitter, CoursierPositionDTO position) {
        try {
            emitter.send(SseEmitter.event()
                    .name("position")
                    .id(position.recordedAt().toString())
                    .data(position, MediaType.APPLICATION_JSON));
        } catch (IOException | IllegalStateException e) {
            // Client parti : on l'oublie, sans gêner les autres.
            unsubscribe(coursierId, emitter);
        }
    }

    private void unsubscribe(UUID coursierId, SseEmitter emitter) {
        List<SseEmitter> list = subscribers.get(coursierId);
        if (list != null) {
            list.remove(emitter);
        }
    }

    /**
     * La position d'un livreur est une donnée sensible (on suit quelqu'un en temps réel) : visible par lui-même,
     * l'admin, et le client à qui il livre une commande en ce moment. Pour les autres : 404, comme un livreur inconnu.
     */
    private void requireVisible(UUID coursierId, CurrentUser me) {
        requireCoursier(coursierId);
        boolean visible = me.isAdmin()
                || coursierId.equals(me.id())
                || orders.existsByConsumer_IdAndCoursier_IdAndStatus(me.id(), coursierId, OrderStatus.DELIVERING);
        if (!visible) {
            throw new ResourceNotFoundException("Coursier", coursierId);
        }
    }

    private void requireCoursier(UUID coursierId) {
        if (!coursiers.existsById(coursierId)) {
            throw new ResourceNotFoundException("Coursier", coursierId);
        }
    }
}
