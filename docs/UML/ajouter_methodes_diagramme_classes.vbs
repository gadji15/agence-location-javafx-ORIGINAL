Option Explicit

' PowerDesigner 16.5 - additive update for an already generated Java OOM.
' Adds the public non-accessor methods implemented by the project's model POJOs.
' It does not create/delete classes or associations, and can be run repeatedly.

Dim mdl, dia
Dim requiredNames, item, cls

Set mdl = ActiveModel
Set dia = ActiveDiagram

If mdl Is Nothing Then
    Err.Raise vbObjectError + 2100, "AgenceLocation UML", _
        "Aucun modele actif. Activez le modele de classes Java."
End If
If dia Is Nothing Then
    Err.Raise vbObjectError + 2101, "AgenceLocation UML", _
        "Aucun diagramme actif. Ouvrez le diagramme de classes."
End If

' Validate the expected model before changing anything.
requiredNames = Split("Client|Parking|Vehicule|Reservation|Contrat|Facture|Paiement|Sanction", "|")
For Each item In requiredNames
    Set cls = FindClass(mdl, CStr(item))
    If cls Is Nothing Then
        Err.Raise vbObjectError + 2102, "AgenceLocation UML", _
            "Classe absente : " & CStr(item) & ". Aucune methode n'a ete ajoutee."
    End If
Next

AddMethod mdl, "Client", "getFullName", "String"
AddMethod mdl, "Client", "toString", "String"
AddMethod mdl, "Parking", "getFullName", "String"
AddMethod mdl, "Parking", "toString", "String"
AddMethod mdl, "Vehicule", "getFullName", "String"
AddMethod mdl, "Vehicule", "toString", "String"
AddMethod mdl, "Reservation", "toString", "String"
AddMethod mdl, "Contrat", "toString", "String"
AddMethod mdl, "Facture", "isPartiellementPayee", "boolean"
AddMethod mdl, "Facture", "toString", "String"
AddMethod mdl, "Sanction", "toString", "String"

Output "Termine : methodes publiques non-accessoires ajoutees aux classes existantes."
Output "Aucune classe ni association n'a ete creee ou supprimee."
Output "Le script est idempotent : les methodes deja presentes sont ignorees."

Sub AddMethod(ByVal targetModel, ByVal className, ByVal methodName, ByVal returnType)
    Dim targetClass, existing, operation
    Set targetClass = FindClass(targetModel, className)
    For Each existing In targetClass.Operations
        If LCase(existing.Code) = LCase(methodName) Then Exit Sub
    Next
    Set operation = targetClass.Operations.CreateNew()
    If operation Is Nothing Then
        Err.Raise vbObjectError + 2110, "AgenceLocation UML", _
            "Impossible de creer la methode " & className & "." & methodName & "."
    End If
    operation.SetNameAndCode methodName, methodName
    operation.ReturnType = returnType
    operation.Comment = "Operation publique presente dans le code Java du modele."
End Sub

Function FindClass(ByVal targetModel, ByVal className)
    Dim candidate
    Set FindClass = Nothing
    For Each candidate In targetModel.Classes
        If LCase(candidate.Name) = LCase(className) Then
            Set FindClass = candidate
            Exit Function
        End If
    Next
End Function
