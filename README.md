/# Agence de location de véhicules — JavaFX

Application desktop Java (JavaFX + MySQL/MariaDB) qui informatise la gestion d'une agence de location de véhicules : clients, véhicules, parkings, réservations, contrats, factures, paiements et sanctions, avec un **espace administrateur** et un **espace client**.

## Fonctionnalités

**Espace administrateur**
- Tableau de bord avec indicateurs
- Clients : ajout, modification, désactivation / suppression, recherche
- Véhicules : CRUD, recherche (marque, modèle, immatriculation), statut (disponible, réservé, loué, maintenance…)
- Parkings : CRUD, capacité
- Réservations : validation (`VALIDE`) / refus / annulation, création directe pour un client au comptoir, contrôle de disponibilité du véhicule sur la période
- Contrats : créés automatiquement à la validation d'une réservation ; statuts en cours, terminé ou résilié ; clôture avec état du retour, kilométrage, frais (retard, carburant, dégradation, remise) et génération de contrats PDF
- Factures : générées automatiquement à la clôture du contrat ; statuts `NON_PAYEE` / `PAYEE`, avec suivi des paiements partiels via les montants réglé et restant dus ; génération de factures PDF détaillées en FCFA
- Paiements : espèces, carte, virement, chèque, Wave, Orange Money, Free Money (montants en FCFA), avec historique des paiements validés ou annulés
- Sanctions : créées automatiquement en cas de dégradation, levées au paiement de la facture
- Statistiques : chiffre d'affaires encaissé calculé à partir des paiements, réservations par période, répartition par statut et top véhicules / clients filtrables par année et mois

**Espace client**
- Inscription et connexion
- Demande de réservation (véhicule, dates, lieux de prise en charge et de retour)
- Suivi de ses réservations, contrats, factures et sanctions (uniquement les siennes)
- Profil et changement de mot de passe

## Stack technique

| Élément | Choix |
|---|---|
| Langage | Java 17+ (testé avec JDK 21) |
| Interface | JavaFX 21, ControlsFX (notifications), CSS |
| Base de données | MySQL / MariaDB via JDBC (MySQL Connector/J 8) |
| Build | Maven (wrapper `mvnw` inclus) |
| Packaging | `jpackage` (application Windows autonome avec Java embarqué) |

Les logos Wave, Orange Money et Free Money utilisés dans les écrans de paiement sont intégrés comme ressources locales dans `src/main/resources/images/payment/`. Les noms Orange Money et Free Money sont affichés à côté de leurs logos. Ces éléments sont purement visuels ; les codes de paiement et les données enregistrées restent inchangés.

## Architecture

```
src/main/java/
├── agencelocation/agencelocationjavafx/   App (point d'entrée JavaFX), Launcher
├── model/        Entités : Client, Vehicule, Parking, Reservation, Contrat, Facture, Paiement, Sanction
├── dao/          Accès aux données (JDBC, requêtes préparées et transactions) — une classe DAO par table
├── view/         Écrans JavaFX construits en Java (sans FXML)
├── Controller/   Logique de présentation et règles métier (navigation, validations, enchaînements)
└── utils/        Configuration BD centralisée, connexions JDBC dédiées, session, notifications, documents
```

## Sécurité des comptes

- Cinq échecs de connexion consécutifs verrouillent le compte pendant quinze minutes. Le compteur est gardé en mémoire pendant l'exécution et remis à zéro à la fermeture de l'application ou après une connexion réussie.
- Une session est déconnectée après soixante minutes sans activité dans l'espace authentifié.
- Les emails sont validés syntaxiquement, sans liste fixe de domaines ; les mots de passe sont comparés exactement, sans suppression des espaces saisis.
- La désactivation d'un client désactive aussi son compte de connexion, et la création du profil client et du compte est atomique.

Cycle métier principal :

```
Demande client (EN_ATTENTE) → Validation admin (VALIDE) → Contrat (EN_COURS, montant provisoire)
→ Restitution / clôture du contrat (frais éventuels) → Facture → Paiement(s) → Sanction levée
```

L'annulation d'une réservation validée marque également son contrat `RESILIE`.
Une facture reste `NON_PAYEE` tant que son solde est positif; un paiement partiel est
présenté à partir des montants réglé et restant dus.
L'enregistrement d'un paiement, la mise à jour de la facture et la levée de sanction
sont effectués dans une seule transaction. Une annulation change le statut des paiements
en `ANNULEE` et recalcule la facture sans supprimer l'historique.
Les suppressions définitives de clients, véhicules, contrats et factures sont refusées
lorsqu'elles effaceraient ou désolidariseraient des réservations, comptes ou données financières;
la désactivation reste disponible pour conserver ces dossiers.

La modélisation (MEA, MLD) et le cahier des charges sont dans [`docs/`](docs/).

## Installation

### 1. Base de données

**XAMPP ou WampServer sous Windows**
1. Démarrer **MySQL/MariaDB** depuis le panneau de contrôle XAMPP ou WampServer.
2. Ouvrir phpMyAdmin → onglet **Importer** → choisir [`sql/agence_location.sql`](sql/agence_location.sql).
   Ce même fichier crée la base si elle n'existe pas, ou met à niveau son schéma
   si elle existe déjà. Les réservations, contrats, factures, paiements et autres
   lignes présentes sont conservés; les exemples sont ajoutés seulement lorsqu'ils
   sont absents. Les statuts et soldes historiques sont harmonisés pour correspondre
   au fonctionnement actuel de l'application.
   **Pour toute installation ou mise à niveau, utilisez uniquement ce fichier SQL** ;
   ne lancez aucune migration séparée. Avant une mise à niveau, exportez une sauvegarde
   de la base depuis phpMyAdmin. Les anciennes colonnes de connexion, si elles existent,
   peuvent rester dans la base : elles ne bloquent pas l'application.

### 2. Lancer l'application

**Depuis les sources** (JDK 17+ requis) :
```bash
./mvnw clean javafx:run
```

**Version Windows prête à l'emploi** : télécharger `AgenceLocation-windows.zip` depuis la page **Releases** du dépôt, décompresser, puis lancer `AgenceLocation.exe` (Java est inclus, aucune installation nécessaire).

Pour reconstruire ce paquet localement (Git Bash) :
```bash
bash scripts/package-windows.sh
```

## Comptes de démonstration

| Rôle | E-mail | Mot de passe |
|---|---|---|
| Administrateur | `admin@agence.com` | `admin123` |
| Client | `client@demo.sn` | `client123` |

Si aucun administrateur n'existe, l'application crée automatiquement `admin@agence.com`
au démarrage et utilise alors `admin123` comme mot de passe initial. Ce mot de passe
n'est pas réappliqué si un compte administrateur existe déjà; un changement de mot de
passe en base reste donc conservé. Le compte administrateur n'est pas un client et ne
doit pas apparaître dans la liste des clients.

## Configuration

Par défaut, l'application se connecte à `jdbc:mysql://localhost:3306/agence_location` avec l'utilisateur `root` sans mot de passe. Adaptez ces valeurs si votre configuration XAMPP/WampServer utilise un autre port, utilisateur ou mot de passe. Elles se surchargent par variables d'environnement :

| Variable | Défaut |
|---|---|
| `DB_URL` | `jdbc:mysql://localhost:3306/agence_location` |
| `DB_USER` | `root` |
| `DB_PASSWORD` | *(vide)* |

## Limites connues

Projet pédagogique — points à améliorer avant un usage réel :
- les mots de passe sont hachés avec BCrypt ; les comptes existants stockés en clair sont convertis lors de leur prochaine connexion réussie ;
- l'envoi d'e-mails est simulé (affichage console).
