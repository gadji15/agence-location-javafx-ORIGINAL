# Extension UML — protection de l'authentification

Cette extension complète l'entité `UTILISATEUR` des diagrammes MEA et MLD existants.
Elle ne modifie ni les rôles, ni les associations avec `CLIENT`, ni le cycle métier
réservation–contrat–facture–paiement.

```mermaid
classDiagram
    class UTILISATEUR {
        int idUtilisateur
        string email
        string motDePasseHash
        enum role
        int idClient
        datetime dateCreation
        datetime dernierAcces
        boolean actif
        smallint tentativesConnexion
        datetime verrouilleJusquA
    }
```

`tentativesConnexion` et `verrouilleJusquA` sont des attributs techniques persistés
pour appliquer la politique de connexion : après cinq échecs consécutifs, le compte
est verrouillé pendant quinze minutes. Une authentification réussie remet ces deux
attributs à zéro/NULL. Le schéma relationnel canonique et la migration d'une base
existante sont fournis respectivement dans `sql/agence_location.sql` et
`sql/migrations/20261204_add_login_protection.sql`.
