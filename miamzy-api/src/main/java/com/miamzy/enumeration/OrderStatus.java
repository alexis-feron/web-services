package com.miamzy.enumeration;

public enum OrderStatus {
    PENDING,    // Créée, en attente de paiement
    PAID,       // Payée, en attente de prise en charge
    DELIVERING, // En cours de livraison
    DELIVERED,  // Livrée
    CANCELLED   // Annulée
}