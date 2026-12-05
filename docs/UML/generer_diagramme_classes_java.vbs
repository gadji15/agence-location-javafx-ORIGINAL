Option Explicit

' Run once in a new Java Object-Oriented Model with an active Class Diagram.
' The Java model stores foreign keys as scalar ID attributes, so this script
' deliberately creates no UML associations.

Dim model
Dim diagram

Set model = ActiveModel
Set diagram = ActiveDiagram

If model Is Nothing Then
    Err.Raise vbObjectError + 1000, "Diagramme de classes", _
        "Aucun modele actif. Ouvrez un nouveau modele oriente objet."
End If

If diagram Is Nothing Then
    Err.Raise vbObjectError + 1001, "Diagramme de classes", _
        "Aucun diagramme actif. Ouvrez un diagramme de classes."
End If

If model.Classes.Count > 0 Then
    Err.Raise vbObjectError + 1002, "Diagramme de classes", _
        "Le modele contient deja des classes. Utilisez un modele Java vide pour eviter les doublons."
End If

AddClass model, diagram, "Client", _
    "idClient:int;nom:String;prenom:String;email:String;telephone:String;" & _
    "adresse:String;permisConduire:String;dateInscription:LocalDateTime;actif:boolean", 0

AddClass model, diagram, "Vehicule", _
    "idVehicule:int;marque:String;modele:String;annee:int;immatriculation:String;" & _
    "carburant:String;kilometrage:int;prixJournalier:double;statut:String;" & _
    "idParking:Integer;actif:boolean", 1

AddClass model, diagram, "Parking", _
    "idParking:int;nom:String;adresse:String;capacite:int;actif:boolean", 2

AddClass model, diagram, "Reservation", _
    "idReservation:int;idClient:int;idVehicule:int;dateDebut:LocalDateTime;" & _
    "dateFin:LocalDateTime;dateDemande:LocalDateTime;statut:String;" & _
    "lieuPriseEnCharge:String;lieuRetour:String", 3

AddClass model, diagram, "Contrat", _
    "idContrat:int;idReservation:int;dateSignature:LocalDateTime;" & _
    "dateDebutEffective:LocalDateTime;dateFinEffective:LocalDateTime;" & _
    "etatRetour:String;kilometrageFinal:int;montantTotal:double;" & _
    "montantProvisoire:double;statut:String;nombreJours:int;" & _
    "prixJournalier:double;sousTotal:double;fraisRetourDiffere:double;" & _
    "fraisCarburant:double;fraisRetard:double;fraisDegradation:double;remise:double", 4

AddClass model, diagram, "Facture", _
    "idFacture:int;idContrat:int;dateEmission:LocalDateTime;" & _
    "montantTotal:double;statut:String;pdfPath:String;datePaiement:LocalDateTime;" & _
    "montantPaye:double;resteAPayer:double", 5

AddClass model, diagram, "Paiement", _
    "idPaiement:int;idFacture:int;mode:String;statut:String;montantPaye:double;" & _
    "devise:String;datePaiement:LocalDateTime;referenceTransaction:String;notes:String", 6

AddClass model, diagram, "Sanction", _
    "idSanction:int;idClient:int;idContrat:Integer;idFacture:Integer;" & _
    "type:String;montant:double;description:String;" & _
    "dateEnregistrement:LocalDateTime;statut:String", 7

Output "Diagramme cree : 8 classes Java et leurs attributs d'instance."
Output "Aucune classe Utilisateur ni association n'a ete ajoutee."

Sub AddClass(ByVal targetModel, ByVal targetDiagram, ByVal className, _
             ByVal fieldList, ByVal classIndex)
    Dim classObject
    Dim classSymbol
    Dim fieldSpecs
    Dim fieldSpec
    Dim fieldParts
    Dim fieldIndex
    Dim fieldCount

    Set classObject = targetModel.Classes.CreateNew()
    If classObject Is Nothing Then
        Err.Raise vbObjectError + 1010, "Diagramme de classes", _
            "Impossible de creer la classe " & className & "."
    End If

    classObject.SetNameAndCode className, className

    fieldSpecs = Split(fieldList, ";")
    fieldCount = UBound(fieldSpecs) + 1

    For fieldIndex = 0 To UBound(fieldSpecs)
        fieldSpec = fieldSpecs(fieldIndex)
        fieldParts = Split(fieldSpec, ":")
        If UBound(fieldParts) <> 1 Then
            Err.Raise vbObjectError + 1011, "Diagramme de classes", _
                "Definition d'attribut invalide dans " & className & ": " & fieldSpec
        End If
        AddAttribute classObject, fieldParts(0), fieldParts(1)
    Next

    Set classSymbol = targetDiagram.AttachObject(classObject)
    If classSymbol Is Nothing Then
        Err.Raise vbObjectError + 1012, "Diagramme de classes", _
            "Impossible d'afficher la classe " & className & " dans le diagramme."
    End If

    classSymbol.Width = 26000
    classSymbol.Height = 1400 + (fieldCount * 1000)
    classSymbol.Position = NewPoint((classIndex Mod 3) * 30000, _
                                    -((classIndex \ 3) * 25000))
End Sub

Sub AddAttribute(ByVal classObject, ByVal attributeName, ByVal dataType)
    Dim attributeObject

    Set attributeObject = classObject.Attributes.CreateNew()
    If attributeObject Is Nothing Then
        Err.Raise vbObjectError + 1020, "Diagramme de classes", _
            "Impossible de creer l'attribut " & attributeName & "."
    End If

    attributeObject.SetNameAndCode attributeName, attributeName
    attributeObject.DataType = dataType
End Sub
