Option Explicit

' PowerDesigner 16.5 - Object-Oriented Model (Java)
' Creates one application use-case diagram from implemented client/admin flows.
' Run only with the new, empty Use Case Diagram active.
' The script does not create payment-provider actors or online payment flows.

Dim mdl, dia
Dim aVisitor, aClient, aAdmin
Dim ucLogin, ucLogout, ucRegister
Dim ucBrowseVehicles, ucCreateReservation, ucManageReservations
Dim ucClientContracts, ucClientInvoices, ucClientSanctions, ucProfile
Dim ucManageClients, ucManageVehicles, ucManageParking
Dim ucManageReservationsAdmin, ucManageContracts, ucManageInvoices
Dim ucManagePayments, ucManageSanctions, ucDashboard, ucStatistics

Set mdl = ActiveModel
Set dia = ActiveDiagram

If mdl Is Nothing Then
    Err.Raise vbObjectError + 3000, "AgenceLocation UC", _
        "Aucun modele actif. Activez le modele de cas d'utilisation vide."
End If

If dia Is Nothing Then
    Err.Raise vbObjectError + 3001, "AgenceLocation UC", _
        "Aucun diagramme actif. Ouvrez le diagramme de cas d'utilisation avant execution."
End If

If mdl.Actors.Count <> 0 Or mdl.UseCases.Count <> 0 Or _
   mdl.UseCaseAssociations.Count <> 0 Then
    Err.Raise vbObjectError + 3002, "AgenceLocation UC", _
        "Le modele contient deja des acteurs, cas d'utilisation ou liens. " & _
        "Utilisez un modele de cas d'utilisation vide pour eviter les doublons."
End If

' Actors
Set aVisitor = AddActor(mdl, dia, "Visiteur", -76000, 48000)
Set aClient = AddActor(mdl, dia, "Client", -76000, -18000)
Set aAdmin = AddActor(mdl, dia, "Administrateur", 76000, -18000)

' Shared access flows
Set ucRegister = AddUseCase(mdl, dia, "Cr" & ChrW(233) & "er un compte client", _
    "Inscription depuis l'espace client.", -28000, 58000)
Set ucLogin = AddUseCase(mdl, dia, "Se connecter", _
    "Authentification selon le role client ou administrateur.", 0, 42000)
Set ucLogout = AddUseCase(mdl, dia, "Se d" & ChrW(233) & "connecter", _
    "Fermeture de la session active.", 0, 25000)

' Client space
Set ucBrowseVehicles = AddUseCase(mdl, dia, "Consulter les v" & ChrW(233) & "hicules", _
    "Consultation du catalogue de vehicules dans l'espace client.", -28000, 5000)
Set ucCreateReservation = AddUseCase(mdl, dia, "Cr" & ChrW(233) & "er une r" & ChrW(233) & "servation", _
    "Demande de reservation d'un vehicule et choix des dates et lieux.", -28000, -10000)
Set ucManageReservations = AddUseCase(mdl, dia, "Consulter ou annuler ses r" & ChrW(233) & "servations", _
    "Consultation et annulation selon le statut et les regles de l'application.", -28000, -25000)
Set ucClientContracts = AddUseCase(mdl, dia, "Consulter ses contrats", _
    "Consultation des contrats du client connecte.", -28000, -40000)
Set ucClientInvoices = AddUseCase(mdl, dia, "Consulter ses factures", _
    "Consultation des factures et de leur solde.", -28000, -55000)
Set ucClientSanctions = AddUseCase(mdl, dia, "Consulter ses sanctions", _
    "Consultation des sanctions associees au client.", -28000, -70000)
Set ucProfile = AddUseCase(mdl, dia, "G" & ChrW(233) & "rer son profil", _
    "Consultation et mise a jour du profil client.", -28000, -85000)

' Administration space
Set ucManageClients = AddUseCase(mdl, dia, "G" & ChrW(233) & "rer les clients", _
    "Rechercher, ajouter, modifier, activer ou desactiver les clients.", 28000, 12000)
Set ucManageVehicles = AddUseCase(mdl, dia, "G" & ChrW(233) & "rer les v" & ChrW(233) & "hicules", _
    "Consulter et administrer les vehicules de location.", 28000, -3000)
Set ucManageParking = AddUseCase(mdl, dia, "G" & ChrW(233) & "rer les parkings", _
    "Administrer les parkings et les affectations de vehicules.", 28000, -18000)
Set ucManageReservationsAdmin = AddUseCase(mdl, dia, "Traiter les r" & ChrW(233) & "servations", _
    "Consulter, valider, refuser ou annuler les demandes.", 28000, -33000)
Set ucManageContracts = AddUseCase(mdl, dia, "G" & ChrW(233) & "rer les contrats", _
    "Creer et suivre les contrats de location.", 28000, -48000)
Set ucManageInvoices = AddUseCase(mdl, dia, "G" & ChrW(233) & "rer les factures", _
    "Creer, consulter et suivre les factures.", 28000, -63000)
Set ucManagePayments = AddUseCase(mdl, dia, "Enregistrer les paiements", _
    "Enregistrer et suivre les paiements saisis dans l'application.", 28000, -78000)
Set ucManageSanctions = AddUseCase(mdl, dia, "G" & ChrW(233) & "rer les sanctions", _
    "Consulter et administrer les sanctions.", 28000, -93000)
Set ucDashboard = AddUseCase(mdl, dia, "Consulter le tableau de bord", _
    "Acces a l'accueil et aux indicateurs de gestion.", 28000, -108000)
Set ucStatistics = AddUseCase(mdl, dia, "Consulter les statistiques", _
    "Consultation des statistiques avec filtres de periode.", 28000, -123000)

' Actor-to-use-case associations
AddAssociation mdl, dia, aVisitor, ucRegister, "Visiteur_CreerCompte"
AddAssociation mdl, dia, aVisitor, ucLogin, "Visiteur_Connexion"

AddAssociation mdl, dia, aClient, ucLogin, "Client_Connexion"
AddAssociation mdl, dia, aClient, ucLogout, "Client_Deconnexion"
AddAssociation mdl, dia, aClient, ucBrowseVehicles, "Client_ConsulterVehicules"
AddAssociation mdl, dia, aClient, ucCreateReservation, "Client_CreerReservation"
AddAssociation mdl, dia, aClient, ucManageReservations, "Client_GererReservations"
AddAssociation mdl, dia, aClient, ucClientContracts, "Client_ConsulterContrats"
AddAssociation mdl, dia, aClient, ucClientInvoices, "Client_ConsulterFactures"
AddAssociation mdl, dia, aClient, ucClientSanctions, "Client_ConsulterSanctions"
AddAssociation mdl, dia, aClient, ucProfile, "Client_GererProfil"

AddAssociation mdl, dia, aAdmin, ucLogin, "Admin_Connexion"
AddAssociation mdl, dia, aAdmin, ucLogout, "Admin_Deconnexion"
AddAssociation mdl, dia, aAdmin, ucManageClients, "Admin_GererClients"
AddAssociation mdl, dia, aAdmin, ucManageVehicles, "Admin_GererVehicules"
AddAssociation mdl, dia, aAdmin, ucManageParking, "Admin_GererParkings"
AddAssociation mdl, dia, aAdmin, ucManageReservationsAdmin, "Admin_TraiterReservations"
AddAssociation mdl, dia, aAdmin, ucManageContracts, "Admin_GererContrats"
AddAssociation mdl, dia, aAdmin, ucManageInvoices, "Admin_GererFactures"
AddAssociation mdl, dia, aAdmin, ucManagePayments, "Admin_EnregistrerPaiements"
AddAssociation mdl, dia, aAdmin, ucManageSanctions, "Admin_GererSanctions"
AddAssociation mdl, dia, aAdmin, ucDashboard, "Admin_TableauBord"
AddAssociation mdl, dia, aAdmin, ucStatistics, "Admin_Statistiques"

Output "Termine : 3 acteurs, 20 cas d'utilisation et 23 associations crees."
Output "Les paiements sont representes comme saisie/suivi interne; aucun prestataire externe n'est suppose."
Output "Enregistrez le modele PowerDesigner apres verification visuelle du diagramme."

Function AddActor(ByVal targetModel, ByVal targetDiagram, ByVal actorName, ByVal x, ByVal y)
    Dim actorObject, actorSymbol
    Set actorObject = targetModel.Actors.CreateNew()
    If actorObject Is Nothing Then
        Err.Raise vbObjectError + 3010, "AgenceLocation UC", _
            "Impossible de creer l'acteur " & actorName & "."
    End If
    actorObject.SetNameAndCode actorName, actorName
    actorObject.Comment = "Acteur externe du systeme de location."

    Set actorSymbol = targetDiagram.AttachObject(actorObject)
    If actorSymbol Is Nothing Then
        Err.Raise vbObjectError + 3011, "AgenceLocation UC", _
            "Impossible d'afficher l'acteur " & actorName & "."
    End If
    actorSymbol.Position = NewPoint(x, y)
    Set AddActor = actorObject
End Function

Function AddUseCase(ByVal targetModel, ByVal targetDiagram, ByVal useCaseName, _
                    ByVal useCaseComment, ByVal x, ByVal y)
    Dim useCaseObject, useCaseSymbol
    Set useCaseObject = targetModel.UseCases.CreateNew()
    If useCaseObject Is Nothing Then
        Err.Raise vbObjectError + 3020, "AgenceLocation UC", _
            "Impossible de creer le cas d'utilisation " & useCaseName & "."
    End If
    useCaseObject.SetNameAndCode useCaseName, MakeCode(useCaseName)
    useCaseObject.Comment = useCaseComment

    Set useCaseSymbol = targetDiagram.AttachObject(useCaseObject)
    If useCaseSymbol Is Nothing Then
        Err.Raise vbObjectError + 3021, "AgenceLocation UC", _
            "Impossible d'afficher le cas d'utilisation " & useCaseName & "."
    End If
    useCaseSymbol.Width = 26000
    useCaseSymbol.Height = 9000
    useCaseSymbol.Position = NewPoint(x, y)
    Set AddUseCase = useCaseObject
End Function

Function MakeCode(ByVal displayName)
    Dim result
    result = Replace(displayName, " ", "_")
    result = Replace(result, ChrW(233), "e")
    result = Replace(result, ChrW(232), "e")
    result = Replace(result, ChrW(234), "e")
    result = Replace(result, ChrW(224), "a")
    result = Replace(result, ChrW(226), "a")
    result = Replace(result, ChrW(231), "c")
    MakeCode = result
End Function

Sub AddAssociation(ByVal targetModel, ByVal targetDiagram, ByVal actorObject, _
                   ByVal useCaseObject, ByVal associationCode)
    Dim associationObject, associationSymbol
    Set associationObject = targetModel.UseCaseAssociations.CreateNew()
    If associationObject Is Nothing Then
        Err.Raise vbObjectError + 3030, "AgenceLocation UC", _
            "Impossible de creer le lien " & associationCode & "."
    End If
    associationObject.SetNameAndCode associationCode, associationCode
    Set associationObject.Object1 = useCaseObject
    Set associationObject.Object2 = actorObject

    Set associationSymbol = targetDiagram.AttachLinkObject(associationObject)
    If associationSymbol Is Nothing Then
        Err.Raise vbObjectError + 3031, "AgenceLocation UC", _
            "Impossible d'afficher le lien " & associationCode & "."
    End If
End Sub
