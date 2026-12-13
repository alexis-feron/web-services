package com.miamzy.enumeration;

/**
 * Rôle d'un compte. Il est fixé par le serveur, jamais par ce que le client envoie :
 * l'inscription publique crée toujours un CLIENT, un COURSIER est créé par un ADMIN,
 * et aucun appel d'API ne crée d'ADMIN. PARTNER n'est jamais un compte : c'est le rôle des jetons partenaires
 * qu'un admin émet (table partner_accesses).
 */
public enum Role {
    CLIENT,   // Commande, paie, consulte ses commandes et son profil
    COURSIER, // Voit les commandes qu'il livre, les marque livrées
    ADMIN,    // Voit tout (back-office)
    PARTNER   // Application partenaire : lecture seule, limitée à ce que son autorisation en base permet
}
