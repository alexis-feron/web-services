package com.miamzy.exception;

/**
 * Action interdite sur une ressource que l'appelant a le droit de voir (ex. modifier le profil d'un autre livreur) :
 * traduite en 403. Une ressource qu'il n'a pas le droit de voir donne un 404, pas un 403.
 */
public class ForbiddenException extends RuntimeException {
    public ForbiddenException(String message) {
        super(message);
    }
}
