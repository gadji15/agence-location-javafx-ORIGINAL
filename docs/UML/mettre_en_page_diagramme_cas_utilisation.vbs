Option Explicit

' PowerDesigner 16.5 - Creates two clean report views from existing use-case objects.
' It does not create/delete actors, use cases, or associations. The old diagram is retained.
' Run with ObjectOrientedModel_2 active after saving a backup of the OOM.

Dim mdl, dClient, dAdmin, aVisitor, aClient, aAdmin
Dim expected, name, uc, sym, createdCount

Set mdl = ActiveModel
If mdl Is Nothing Then
    Err.Raise vbObjectError + 3200, "AgenceLocation UC Report", _
        "Activez ObjectOrientedModel_2 avant execution."
End If

If mdl.Actors.Count <> 3 Or mdl.UseCases.Count <> 20 Or mdl.UseCaseAssociations.Count <> 23 Then
    Err.Raise vbObjectError + 3201, "AgenceLocation UC Report", _
        "Le modele ne contient pas exactement les 3 acteurs, 20 cas et 23 liens attendus. Aucun changement effectue."
End If

If DiagramExists(mdl, "UC_Espace_Client") Or DiagramExists(mdl, "UC_Administration") Then
    Err.Raise vbObjectError + 3202, "AgenceLocation UC Report", _
        "Les vues de rapport existent deja. Aucun doublon n'a ete cree."
End If

Set aVisitor = FindActor(mdl, "Visiteur")
Set aClient = FindActor(mdl, "Client")
Set aAdmin = FindActor(mdl, "Administrateur")
If aVisitor Is Nothing Or aClient Is Nothing Or aAdmin Is Nothing Then
    Err.Raise vbObjectError + 3203, "AgenceLocation UC Report", _
        "Un acteur requis est absent. Aucun changement effectue."
End If

Set dClient = mdl.UseCaseDiagrams.CreateNew()
dClient.SetNameAndCode "Espace Client", "UC_Espace_Client"
Set dAdmin = mdl.UseCaseDiagrams.CreateNew()
dAdmin.SetNameAndCode "Administration", "UC_Administration"

' Client diagram: two compact columns, actors remain outside the use-case area.
PlaceActor dClient, aVisitor, -76000, 43000
PlaceActor dClient, aClient, -76000, -12000
PlaceUseCase dClient, mdl, "Creer un compte client", -25000, 43000
PlaceUseCase dClient, mdl, "Se connecter", 25000, 43000
PlaceUseCase dClient, mdl, "Se deconnecter", 0, 26000
PlaceUseCase dClient, mdl, "Consulter les vehicules", -25000, 5000
PlaceUseCase dClient, mdl, "Creer une reservation", -25000, -10000
PlaceUseCase dClient, mdl, "Consulter ou annuler ses reservations", -25000, -25000
PlaceUseCase dClient, mdl, "Consulter ses contrats", -25000, -40000
PlaceUseCase dClient, mdl, "Consulter ses factures", 25000, 5000
PlaceUseCase dClient, mdl, "Consulter ses sanctions", 25000, -10000
PlaceUseCase dClient, mdl, "Gerer son profil", 25000, -25000
AttachRoleLinks dClient, mdl, "Visiteur"
AttachRoleLinks dClient, mdl, "Client"

' Admin diagram: two columns, with authentication shared by the admin role only.
PlaceActor dAdmin, aAdmin, -76000, -5000
PlaceUseCase dAdmin, mdl, "Se connecter", -25000, 43000
PlaceUseCase dAdmin, mdl, "Se deconnecter", 25000, 43000
PlaceUseCase dAdmin, mdl, "Gerer les clients", -25000, 25000
PlaceUseCase dAdmin, mdl, "Gerer les vehicules", -25000, 9000
PlaceUseCase dAdmin, mdl, "Gerer les parkings", -25000, -7000
PlaceUseCase dAdmin, mdl, "Traiter les reservations", -25000, -23000
PlaceUseCase dAdmin, mdl, "Gerer les contrats", -25000, -39000
PlaceUseCase dAdmin, mdl, "Gerer les factures", 25000, 25000
PlaceUseCase dAdmin, mdl, "Enregistrer les paiements", 25000, 9000
PlaceUseCase dAdmin, mdl, "Gerer les sanctions", 25000, -7000
PlaceUseCase dAdmin, mdl, "Consulter le tableau de bord", 25000, -23000
PlaceUseCase dAdmin, mdl, "Consulter les statistiques", 25000, -39000
AttachRoleLinks dAdmin, mdl, "Administrateur"

Output "Deux nouvelles vues ont ete creees; le diagramme d'origine est conserve."
Output "Espace Client : Visiteur et Client. Administration : Administrateur."
Output "Les liens sont rattaches de nouveau dans chaque vue; reglez chaque page en paysage avant export PDF."

Sub PlaceActor(ByVal targetDiagram, ByVal actorObject, ByVal x, ByVal y)
    Dim actorSymbol
    Set actorSymbol = targetDiagram.AttachObject(actorObject)
    If actorSymbol Is Nothing Then Err.Raise vbObjectError + 3210, "AgenceLocation UC Report", _
        "Impossible d'afficher l'acteur " & actorObject.Name & "."
    actorSymbol.Position = NewPoint(x, y)
End Sub

Sub PlaceUseCase(ByVal targetDiagram, ByVal targetModel, ByVal useCaseCode, ByVal x, ByVal y)
    Dim useCaseObject, useCaseSymbol
    Set useCaseObject = FindUseCaseByCode(targetModel, useCaseCode)
    If useCaseObject Is Nothing Then Err.Raise vbObjectError + 3211, "AgenceLocation UC Report", _
        "Cas d'utilisation absent : " & useCaseCode & "."
    Set useCaseSymbol = targetDiagram.AttachObject(useCaseObject)
    If useCaseSymbol Is Nothing Then Err.Raise vbObjectError + 3212, "AgenceLocation UC Report", _
        "Impossible d'afficher le cas " & useCaseCode & "."
    useCaseSymbol.Width = 42000
    useCaseSymbol.Height = 10000
    useCaseSymbol.Position = NewPoint(x, y)
    useCaseSymbol.FontList = "STRN 0 Arial,12,N" & vbCrLf & _
                             "DISPNAME 0 Arial,12,N"
    useCaseSymbol.LineColor = RGB(32, 105, 160)
    useCaseSymbol.FillColor = RGB(240, 247, 252)
    useCaseSymbol.LineWidth = 1
End Sub

Sub AttachRoleLinks(ByVal targetDiagram, ByVal targetModel, ByVal actorName)
    Dim linkObject, linkSymbol
    For Each linkObject In targetModel.UseCaseAssociations
        If Not linkObject.Object2 Is Nothing Then
            If CStr(linkObject.Object2.Name) = actorName Then
                Set linkSymbol = targetDiagram.AttachLinkObject(linkObject)
                If linkSymbol Is Nothing Then Err.Raise vbObjectError + 3213, _
                    "AgenceLocation UC Report", "Impossible de rattacher un lien de " & actorName & "."
            End If
        End If
    Next
End Sub

Function FindActor(ByVal targetModel, ByVal actorName)
    Dim item
    Set FindActor = Nothing
    For Each item In targetModel.Actors
        If CStr(item.Name) = actorName Then Set FindActor = item : Exit Function
    Next
End Function

Function FindUseCaseByCode(ByVal targetModel, ByVal codeName)
    Dim item
    Set FindUseCaseByCode = Nothing
    For Each item In targetModel.UseCases
        If LCase(Replace(CStr(item.Code), "_", " ")) = LCase(Replace(codeName, "_", " ")) Then
            Set FindUseCaseByCode = item : Exit Function
        End If
    Next
End Function

Function DiagramExists(ByVal targetModel, ByVal codeName)
    Dim item
    DiagramExists = False
    For Each item In targetModel.UseCaseDiagrams
        If LCase(CStr(item.Code)) = LCase(codeName) Then DiagramExists = True : Exit Function
    Next
End Function
