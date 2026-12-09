Option Explicit

' PowerDesigner 16.5 - Object-Oriented Model (Java)
' Builds the eight model POJOs and the FK-derived domain associations.
' Associations are documented as DAO/database relationships: Java POJOs store
' scalar IDs and do not expose direct object-reference fields for these links.
' Run only in a new, empty Java OOM with its Class Diagram active.

Dim mdl, dia
Dim cClient, cParking, cVehicule, cReservation
Dim cContrat, cFacture, cPaiement, cSanction

Set mdl = ActiveModel
Set dia = ActiveDiagram

If mdl Is Nothing Then
    Err.Raise vbObjectError + 2000, "AgenceLocation UML", _
        "Aucun modele actif. Activez le modele de classes Java vide."
End If

If dia Is Nothing Then
    Err.Raise vbObjectError + 2001, "AgenceLocation UML", _
        "Aucun diagramme actif. Ouvrez le diagramme de classes avant execution."
End If

If mdl.Classes.Count <> 0 Or mdl.Associations.Count <> 0 Then
    Err.Raise vbObjectError + 2003, "AgenceLocation UML", _
        "Le modele contient deja des classes ou associations. Utilisez un modele Java vide."
End If

' Classes and every non-static instance field currently declared in model/*.java.
' UI projection fields are retained because they are real Java fields.
Set cClient = AddClass(mdl, dia, "Client", _
    "idClient:int;nom:String;prenom:String;email:String;telephone:String;" & _
    "adresse:String;permisConduire:String;dateInscription:LocalDateTime;actif:boolean", _
    0, 0)

Set cParking = AddClass(mdl, dia, "Parking", _
    "idParking:int;nom:String;adresse:String;capacite:int;actif:boolean", _
    0, -26000)

Set cVehicule = AddClass(mdl, dia, "Vehicule", _
    "idVehicule:int;marque:String;modele:String;annee:int;immatriculation:String;" & _
    "carburant:String;kilometrage:int;prixJournalier:double;statut:String;" & _
    "idParking:Integer;actif:boolean", _
    0, -42000)

Set cReservation = AddClass(mdl, dia, "Reservation", _
    "idReservation:int;idClient:int;idVehicule:int;dateDebut:LocalDateTime;" & _
    "dateFin:LocalDateTime;dateDemande:LocalDateTime;statut:String;" & _
    "lieuPriseEnCharge:String;lieuRetour:String;nomClientAffichage:String;" & _
    "vehiculeAffichage:String;immatriculationAffichage:String", _
    48000, 0)

Set cContrat = AddClass(mdl, dia, "Contrat", _
    "idContrat:int;idReservation:int;dateSignature:LocalDateTime;" & _
    "dateDebutEffective:LocalDateTime;dateFinEffective:LocalDateTime;" & _
    "etatRetour:String;kilometrageFinal:int;montantTotal:double;" & _
    "montantProvisoire:double;statut:String;nombreJours:int;prixJournalier:double;" & _
    "sousTotal:double;fraisRetourDiffere:double;fraisCarburant:double;" & _
    "fraisRetard:double;fraisDegradation:double;remise:double;" & _
    "nomClientAffichage:String;vehiculeAffichage:String", _
    48000, -27000)

Set cFacture = AddClass(mdl, dia, "Facture", _
    "idFacture:int;idContrat:int;dateEmission:LocalDateTime;montantTotal:double;" & _
    "statut:String;pdfPath:String;datePaiement:LocalDateTime;" & _
    "montantPaye:double;resteAPayer:double", _
    98000, 0)

Set cPaiement = AddClass(mdl, dia, "Paiement", _
    "idPaiement:int;idFacture:int;mode:String;statut:String;montantPaye:double;" & _
    "devise:String;datePaiement:LocalDateTime;referenceTransaction:String;notes:String", _
    98000, -22000)

Set cSanction = AddClass(mdl, dia, "Sanction", _
    "idSanction:int;idClient:int;idContrat:Integer;idFacture:Integer;type:String;" & _
    "montant:double;description:String;dateEnregistrement:LocalDateTime;statut:String", _
    148000, 0)

' Public non-accessor operations implemented in the Java model classes.
AddOperationIfMissing cClient, "getFullName", "String"
AddOperationIfMissing cClient, "toString", "String"
AddOperationIfMissing cParking, "getFullName", "String"
AddOperationIfMissing cParking, "toString", "String"
AddOperationIfMissing cVehicule, "getFullName", "String"
AddOperationIfMissing cVehicule, "toString", "String"
AddOperationIfMissing cReservation, "toString", "String"
AddOperationIfMissing cContrat, "toString", "String"
AddOperationIfMissing cFacture, "isPartiellementPayee", "boolean"
AddOperationIfMissing cFacture, "toString", "String"
AddOperationIfMissing cSanction, "toString", "String"

' Associations mirror the real SQL foreign keys where both Java POJOs exist.
' Object1 is the referenced/parent class; Object2 is the referencing/child class.
AddAssociation mdl, dia, cParking, cVehicule, _
    "AffectationParkingVehicule", "vehicule", "0..1", "0..*", _
    "Un vehicule peut etre affecte a zero ou un parking; un parking peut accueillir plusieurs vehicules. FK nullable idParking."

AddAssociation mdl, dia, cClient, cReservation, _
    "ReservationClient", "reservations", "1..1", "0..*", _
    "Chaque reservation reference exactement un client; un client peut avoir plusieurs reservations. FK idClient obligatoire."

AddAssociation mdl, dia, cVehicule, cReservation, _
    "ReservationVehicule", "reservations", "1..1", "0..*", _
    "Chaque reservation reference exactement un vehicule; un vehicule peut apparaitre dans plusieurs reservations. FK idVehicule obligatoire."

AddAssociation mdl, dia, cReservation, cContrat, _
    "ContratReservation", "contrat", "1..1", "0..1", _
    "Chaque contrat reference une reservation; une reservation peut avoir au plus un contrat (FK unique idReservation)."

AddAssociation mdl, dia, cContrat, cFacture, _
    "FactureContrat", "facture", "1..1", "0..1", _
    "Chaque facture reference un contrat; un contrat peut avoir au plus une facture (FK unique idContrat)."

AddAssociation mdl, dia, cFacture, cPaiement, _
    "PaiementFacture", "paiements", "1..1", "0..*", _
    "Chaque paiement reference une facture; une facture peut recevoir plusieurs paiements. FK idFacture obligatoire."

AddAssociation mdl, dia, cClient, cSanction, _
    "SanctionClient", "sanctions", "1..1", "0..*", _
    "Chaque sanction reference un client; un client peut avoir plusieurs sanctions. FK idClient obligatoire."

AddAssociation mdl, dia, cContrat, cSanction, _
    "SanctionContrat", "sanctions", "0..1", "0..*", _
    "Une sanction peut etre liee a zero ou un contrat; un contrat peut concerner plusieurs sanctions. FK idContrat nullable."

AddAssociation mdl, dia, cFacture, cSanction, _
    "SanctionFacture", "sanctions", "0..1", "0..*", _
    "Une sanction peut etre liee a zero ou une facture; une facture peut porter plusieurs sanctions. FK idFacture nullable."

' Keep the technical utilisateur table out of this Java class diagram:
' there is no model/Utilisateur.java POJO in the project.
' Re-layout is supported by the PowerDesigner OOM scripting API.
dia.AutoLayoutWithOptions(2)

Output "Termine : 8 classes Java, 9 associations derivees des FK et champs d'instance complets."
Output "Aucune classe Utilisateur : aucun POJO model.Utilisateur n'existe dans le code."
Output "Les associations sont documentees comme liens de persistance geres par les DAO."

Function AddClass(ByVal targetModel, ByVal targetDiagram, ByVal className, _
                  ByVal fieldList, ByVal x, ByVal y)
    Dim cls, sym, specs, parts, i, fieldCount

    Set cls = targetModel.Classes.CreateNew()
    If cls Is Nothing Then
        Err.Raise vbObjectError + 2010, "AgenceLocation UML", _
            "Impossible de creer la classe " & className & "."
    End If
    cls.SetNameAndCode className, className
    cls.Comment = "POJO Java du package model; attributs d'instance releves du code source."

    specs = Split(fieldList, ";")
    fieldCount = UBound(specs) + 1
    For i = 0 To UBound(specs)
        parts = Split(specs(i), ":")
        If UBound(parts) <> 1 Then
            Err.Raise vbObjectError + 2011, "AgenceLocation UML", _
                "Attribut mal defini pour " & className & ": " & specs(i)
        End If
        AddAttribute cls, parts(0), parts(1)
    Next

    Set sym = targetDiagram.AttachObject(cls)
    If sym Is Nothing Then
        Err.Raise vbObjectError + 2012, "AgenceLocation UML", _
            "Impossible d'afficher la classe " & className & "."
    End If
    sym.Width = 42000
    sym.Height = 1800 + (fieldCount * 900)
    sym.Position = NewPoint(x, y)
    Set AddClass = cls
End Function

Sub AddAttribute(ByVal cls, ByVal attributeName, ByVal dataType)
    Dim attr
    Set attr = cls.Attributes.CreateNew()
    If attr Is Nothing Then
        Err.Raise vbObjectError + 2020, "AgenceLocation UML", _
            "Impossible de creer l'attribut " & attributeName & "."
    End If
    attr.SetNameAndCode attributeName, attributeName
    attr.DataType = dataType
End Sub

Sub AddOperationIfMissing(ByVal cls, ByVal operationName, ByVal returnType)
    Dim existing, operation
    For Each existing In cls.Operations
        If LCase(existing.Code) = LCase(operationName) Then Exit Sub
    Next
    Set operation = cls.Operations.CreateNew()
    If operation Is Nothing Then
        Err.Raise vbObjectError + 2021, "AgenceLocation UML", _
            "Impossible de creer la methode " & cls.Name & "." & operationName & "."
    End If
    operation.SetNameAndCode operationName, operationName
    operation.ReturnType = returnType
    operation.Comment = "Operation publique presente dans le code Java du modele."
End Sub

Sub AddAssociation(ByVal targetModel, ByVal targetDiagram, _
                   ByVal classA, ByVal classB, ByVal associationCode, _
                   ByVal roleBName, ByVal roleAMultiplicity, _
                   ByVal roleBMultiplicity, ByVal relationComment)
    Dim assoc, sym
    Set assoc = targetModel.Associations.CreateNew()
    If assoc Is Nothing Then
        Err.Raise vbObjectError + 2030, "AgenceLocation UML", _
            "Impossible de creer l'association " & associationCode & "."
    End If
    assoc.SetNameAndCode associationCode, associationCode
    assoc.Comment = relationComment & _
        " Lien logique de persistance gere par les DAO; pas de reference objet directe dans les POJO."
    Set assoc.Object1 = classA
    Set assoc.Object2 = classB
    assoc.RoleAName = LCase(classA.Name)
    assoc.RoleBName = roleBName
    assoc.RoleAMultiplicity = roleAMultiplicity
    assoc.RoleBMultiplicity = roleBMultiplicity
    assoc.RoleANavigability = 0
    assoc.RoleBNavigability = 0

    Set sym = targetDiagram.AttachLinkObject(assoc)
    If sym Is Nothing Then
        Err.Raise vbObjectError + 2031, "AgenceLocation UML", _
            "Impossible d'afficher l'association " & associationCode & "."
    End If
End Sub
