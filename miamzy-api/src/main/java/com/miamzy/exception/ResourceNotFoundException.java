package com.miamzy.exception;

import java.util.UUID;

/** Ressource introuvable : traduite en 404. */
public class ResourceNotFoundException extends RuntimeException {
    public ResourceNotFoundException(String resource, UUID id) {
        super(resource + " " + id + " introuvable");
    }
}
