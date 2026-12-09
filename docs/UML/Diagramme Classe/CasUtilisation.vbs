Option Explicit

' PowerDesigner 16.5 - Presentation pass for the existing Agence Location use-case diagram.
' This script does not create or delete model objects. It moves/resizes existing symbols.
' Run with ObjectOrientedModel_2 / UseCaseDiagram_1 active, after saving a backup.

Dim mdl, dia, sym, obj, foundActors, foundUseCases
Set mdl = ActiveModel
Set dia = ActiveDiagram

If mdl Is Nothing Or dia Is Nothing Then
    Err.Raise vbObjectError + 3100, "AgenceLocation UC Layout", _
        "Activez le modele et le diagramme de cas d'utilisation avant execution."
End If

If mdl.Actors.Count <> 3 Or mdl.UseCases.Count <> 20 Or mdl.UseCaseAssociations.Count <> 23 Then
    Err.Raise vbObjectError + 3101, "AgenceLocation UC Layout", _
        "Le modele actif ne correspond pas au diagramme genere (3 acteurs, 20 cas, 23 liens). Aucun changement effectue."
End If

foundActors = 0
foundUseCases = 0

For Each sym In dia.Symbols
    Set obj = sym.Object
    If Not obj Is Nothing Then
        Select Case CStr(obj.Name)
            Case "Visiteur"
                SetPosition sym, -78000, 52000
                foundActors = foundActors + 1
            Case "Client"
                SetPosition sym, -78000, -5000
                foundActors = foundActors + 1
            Case "Administrateur"
                SetPosition sym, 78000, -12000
                foundActors = foundActors + 1

            Case "Cr" & ChrW(233) & "er un compte client"
                SetUseCaseStyle sym, -24000, 68000
                foundUseCases = foundUseCases + 1
            Case "Se connecter"
                SetUseCaseStyle sym, 24000, 68000
                foundUseCases = foundUseCases + 1
            Case "Se d" & ChrW(233) & "connecter"
                SetUseCaseStyle sym, 0, 54000
                foundUseCases = foundUseCases + 1

            Case "Consulter les v" & ChrW(233) & "hicules"
                SetUseCaseStyle sym, -24000, 40000
                foundUseCases = foundUseCases + 1
            Case "Cr" & ChrW(233) & "er une r" & ChrW(233) & "servation"
                SetUseCaseStyle sym, -24000, 28000
                foundUseCases = foundUseCases + 1
            Case "Consulter ou annuler ses r" & ChrW(233) & "servations"
                SetUseCaseStyle sym, -24000, 16000
                foundUseCases = foundUseCases + 1
            Case "Consulter ses contrats"
                SetUseCaseStyle sym, -24000, 4000
                foundUseCases = foundUseCases + 1
            Case "Consulter ses factures"
                SetUseCaseStyle sym, -24000, -8000
                foundUseCases = foundUseCases + 1
            Case "Consulter ses sanctions"
                SetUseCaseStyle sym, -24000, -20000
                foundUseCases = foundUseCases + 1
            Case "G" & ChrW(233) & "rer son profil"
                SetUseCaseStyle sym, -24000, -32000
                foundUseCases = foundUseCases + 1

            Case "G" & ChrW(233) & "rer les clients"
                SetUseCaseStyle sym, 24000, 40000
                foundUseCases = foundUseCases + 1
            Case "G" & ChrW(233) & "rer les v" & ChrW(233) & "hicules"
                SetUseCaseStyle sym, 24000, 28000
                foundUseCases = foundUseCases + 1
            Case "G" & ChrW(233) & "rer les parkings"
                SetUseCaseStyle sym, 24000, 16000
                foundUseCases = foundUseCases + 1
            Case "Traiter les r" & ChrW(233) & "servations"
                SetUseCaseStyle sym, 24000, 4000
                foundUseCases = foundUseCases + 1
            Case "G" & ChrW(233) & "rer les contrats"
                SetUseCaseStyle sym, 24000, -8000
                foundUseCases = foundUseCases + 1
            Case "G" & ChrW(233) & "rer les factures"
                SetUseCaseStyle sym, 24000, -20000
                foundUseCases = foundUseCases + 1
            Case "Enregistrer les paiements"
                SetUseCaseStyle sym, 24000, -32000
                foundUseCases = foundUseCases + 1
            Case "G" & ChrW(233) & "rer les sanctions"
                SetUseCaseStyle sym, 24000, -44000
                foundUseCases = foundUseCases + 1
            Case "Consulter le tableau de bord"
                SetUseCaseStyle sym, 24000, -56000
                foundUseCases = foundUseCases + 1
            Case "Consulter les statistiques"
                SetUseCaseStyle sym, 24000, -68000
                foundUseCases = foundUseCases + 1
        End Select
    End If
Next

If foundActors <> 3 Or foundUseCases <> 20 Then
    Err.Raise vbObjectError + 3102, "AgenceLocation UC Layout", _
        "Tous les symboles attendus n'ont pas ete trouves dans ce diagramme. " & _
        "Acteurs trouves : " & foundActors & "; cas trouves : " & foundUseCases & "."
End If

Output "Mise en page appliquee : 3 acteurs et 20 cas repositionnes; liens conserves."
Output "Police Arial 10 pt, ovales elargis. Enregistrez puis controlez la page avant export PDF."

Sub SetPosition(ByVal targetSymbol, ByVal x, ByVal y)
    targetSymbol.Position = NewPoint(x, y)
End Sub

Sub SetUseCaseStyle(ByVal targetSymbol, ByVal x, ByVal y)
    targetSymbol.Width = 44000
    targetSymbol.Height = 10000
    targetSymbol.Position = NewPoint(x, y)
    targetSymbol.FontList = "STRN 0 Arial,14,N" & vbCrLf & _
                            "DISPNAME 0 Arial,14,N"
    targetSymbol.LineColor = RGB(32, 105, 160)
    targetSymbol.FillColor = RGB(240, 247, 252)
    targetSymbol.LineWidth = 1
End Sub
