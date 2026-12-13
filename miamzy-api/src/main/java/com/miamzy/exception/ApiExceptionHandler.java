package com.miamzy.exception;

import com.miamzy.model.dto.ErrorDTO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.TypeMismatchException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.core.PropertyReferenceException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import tools.jackson.databind.exc.InvalidFormatException;
import java.net.URI;
import java.util.List;

/**
 * Point unique de traduction des erreurs : toutes les réponses d'erreur sont des ProblemDetail (RFC 9457).
 * Les exceptions Spring MVC (JSON illisible, route inconnue, méthode non permise...) sont déjà gérées
 * par {@link ResponseEntityExceptionHandler} avec la même forme.
 */
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler(ResourceNotFoundException.class)
    ProblemDetail handleNotFound(ResourceNotFoundException ex, HttpServletRequest request) {
        return withInstance(ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage()), request);
    }

    @ExceptionHandler(ConflictException.class)
    ProblemDetail handleConflict(ConflictException ex, HttpServletRequest request) {
        return withInstance(ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage()), request);
    }

    @ExceptionHandler(InvalidCredentialsException.class)
    ResponseEntity<ProblemDetail> handleInvalidCredentials(InvalidCredentialsException ex, HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .header(HttpHeaders.WWW_AUTHENTICATE, "Bearer")
                .body(withInstance(ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, ex.getMessage()), request));
    }

    @ExceptionHandler(TooManyLoginAttemptsException.class)
    ResponseEntity<ProblemDetail> handleTooManyLoginAttempts(TooManyLoginAttemptsException ex, HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header(HttpHeaders.RETRY_AFTER, String.valueOf(ex.getRetryAfterSeconds()))
                .body(withInstance(ProblemDetail.forStatusAndDetail(HttpStatus.TOO_MANY_REQUESTS, ex.getMessage()), request));
    }

    @ExceptionHandler(ForbiddenException.class)
    ProblemDetail handleForbidden(ForbiddenException ex, HttpServletRequest request) {
        return withInstance(ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, ex.getMessage()), request);
    }

    @ExceptionHandler(InvalidFieldException.class)
    ProblemDetail handleInvalidField(InvalidFieldException ex, HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.UNPROCESSABLE_CONTENT,
                "La requête contient des valeurs invalides, voir 'errors'"
        );
        problem.setProperty("errors", List.of(new ErrorDTO.FieldError(ex.getField(), ex.getMessage())));
        return withInstance(problem, request);
    }

    /** Tri demandé sur une propriété qui n'existe pas (?sort=foo). */
    @ExceptionHandler(PropertyReferenceException.class)
    ProblemDetail handleBadSort(PropertyReferenceException ex, HttpServletRequest request) {
        return withInstance(ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
                "Tri impossible : la propriété '" + ex.getPropertyName() + "' n'existe pas"), request);
    }

    /** Filet de sécurité si une contrainte de la base est violée malgré les vérifications du service. */
    @ExceptionHandler(DataIntegrityViolationException.class)
    ProblemDetail handleDataIntegrity(DataIntegrityViolationException ex, HttpServletRequest request) {
        log.warn("Contrainte d'intégrité violée", ex);
        return withInstance(ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
                "L'opération viole une contrainte des données (valeur déjà utilisée ou ressource encore référencée)"), request);
    }

    /** Dernier recours : jamais de trace Java dans la réponse, mais la même forme d'erreur. */
    @ExceptionHandler(Exception.class)
    ProblemDetail handleUnexpected(Exception ex, HttpServletRequest request) {
        log.error("Erreur inattendue", ex);
        return withInstance(ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR,
                "Erreur interne du serveur, réessayez plus tard"), request);
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        List<ErrorDTO.FieldError> errors = ex.getBindingResult().getFieldErrors().stream()
                .map(e -> new ErrorDTO.FieldError(e.getField(), e.getDefaultMessage()))
                .toList();
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.UNPROCESSABLE_CONTENT,
                "La requête contient des champs invalides, voir 'errors'"
        );
        problem.setProperty("errors", errors);
        return handleExceptionInternal(ex, problem, headers, HttpStatus.UNPROCESSABLE_CONTENT, request);
    }

    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(
            HttpMessageNotReadableException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        // Si l'erreur vient d'une valeur d'Enum inconnue (ex. statut de commande invalide) -> 422
        if (ex.getCause() instanceof InvalidFormatException ife && ife.getTargetType().isEnum()) {
            String field = ife.getPath().isEmpty() ? "unknown" : ife.getPath().getLast().getPropertyName();
            ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                    HttpStatus.UNPROCESSABLE_CONTENT,
                    "Valeur non autorisée pour le champ '" + field + "'"
            );
            problem.setProperty("errors", List.of(new ErrorDTO.FieldError(field, "valeur invalide : " + ife.getValue())));
            return handleExceptionInternal(ex, problem, headers, HttpStatus.UNPROCESSABLE_CONTENT, request);
        }
        ProblemDetail body = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
                "Corps de requête illisible : JSON mal formé");
        return handleExceptionInternal(ex, body, headers, status, request);
    }

    @Override
    protected ResponseEntity<Object> handleTypeMismatch(
            TypeMismatchException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        ProblemDetail body = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
                "Le paramètre '" + ex.getPropertyName() + "' a une valeur invalide : '" + ex.getValue() + "'");
        return handleExceptionInternal(ex, body, headers, status, request);
    }

    /** Toutes les erreurs gérées par Spring MVC passent ici : on y ajoute le chemin de la requête. */
    @Override
    protected ResponseEntity<Object> createResponseEntity(
            Object body, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        if (body instanceof ProblemDetail problem && request instanceof ServletWebRequest servletRequest) {
            withInstance(problem, servletRequest.getRequest());
        }
        return super.createResponseEntity(body, headers, status, request);
    }

    private static ProblemDetail withInstance(ProblemDetail problem, HttpServletRequest request) {
        if (problem.getInstance() == null) {
            problem.setInstance(URI.create(request.getRequestURI()));
        }
        return problem;
    }

    private static ProblemDetail validationProblem(List<ErrorDTO.FieldError> errors) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
                "La requête contient des champs invalides, voir 'errors'");
        problem.setProperty("errors", errors);
        return problem;
    }

    @ExceptionHandler(org.springframework.security.access.AccessDeniedException.class)
    ProblemDetail handleAccessDenied(org.springframework.security.access.AccessDeniedException ex, HttpServletRequest request) {
        return withInstance(ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN,
                "Accès refusé : droits insuffisants"), request);
    }

    @ExceptionHandler(org.springframework.security.core.AuthenticationException.class)
    ProblemDetail handleAuthentication(org.springframework.security.core.AuthenticationException ex, HttpServletRequest request) {
        return withInstance(ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED,
                "Identifiants invalides ou jeton expiré"), request);
    }
}
