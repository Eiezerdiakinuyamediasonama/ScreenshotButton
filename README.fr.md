# Screenshot Button

Application Android avec un **bouton flottant permanent** qui capture l'écran d'un seul
toucher, via l'API `AccessibilityService.takeScreenshot()` (Android 11 / API 30+).
Pas de MediaProjection → **aucune demande de confirmation répétée** après la configuration.

## Architecture

- **`ScreenshotService`** (AccessibilityService) : affiche le bouton flottant
  (`WindowManager` + `TYPE_APPLICATION_OVERLAY`) **et** exécute `takeScreenshot()`.
  Tout est dans le même service → le clic appelle directement la capture, sans IPC.
- **`MainActivity`** : écran de configuration pour accorder les deux autorisations
  (affichage par-dessus les autres applis, puis activation du service d'accessibilité).
- La capture est enregistrée dans **Pictures/Screenshots** via `MediaStore`
  (aucune permission de stockage nécessaire sur API 30+).

## Autorisations

| Autorisation | Pourquoi | Quand |
|---|---|---|
| `SYSTEM_ALERT_WINDOW` | Dessiner le bouton flottant | Accordée une fois dans MainActivity |
| Service d'accessibilité | `takeScreenshot()` | Activé une fois dans les réglages |

## Compiler et installer

1. Ouvrir ce dossier dans **Android Studio** (il crée `local.properties` et le wrapper Gradle).
2. Brancher le téléphone (débogage USB activé) → vérifier avec `adb devices`.
3. **Run ▶** ou en ligne de commande :
   ```
   gradlew.bat installDebug
   ```
4. Dans l'app : accorder l'affichage par-dessus, puis activer le service d'accessibilité.
   Le bouton flottant apparaît — déplaçable, et un toucher capture l'écran.

## Notes

- `minSdk = 30` car `takeScreenshot()` existe depuis Android 11.
- Le bouton se masque brièvement pendant la capture pour ne pas apparaître dans l'image.
- Limite système : `takeScreenshot()` est throttlé (~1 capture par seconde).
