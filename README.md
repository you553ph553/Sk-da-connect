# OctaviaData

Application Android (Kotlin & Jetpack Compose) en français, conçue pour lire, enregistrer et exploiter en **lecture seule** les données d'une **Škoda Octavia 2020**.

**Principe fondamental :** aucune valeur n'est jamais inventée. Si un capteur ou une permission n'est pas disponible, l'application affiche explicitement **`Non disponible`**.

---

## Architecture

- **MVVM** + `StateFlow` / Coroutines / `Flow`
- **Room** (stockage 100 % local sur l'appareil : trajets, pleins en MAD, journal de diagnostic)
- **DataStore Preferences** (source active, scénario de simulation, thème sombre/clair)
- **Interface unique `VehicleDataSource`** avec 3 implémentations :
  1. `AndroidAutoVehicleDataSource` — Car App Library (`androidx.car.app:app` et `app-projected`, catégorie `IOT`, **Car App API 3 minimum**).
  2. `SimulationVehicleDataSource` — mode simulation complet (Ville, Route nationale, Autoroute, **Capteurs partiels** pour valider l'affichage `Non disponible`).
  3. `Obd2VehicleDataSource` — squelette prêt pour la **Phase 2** (ELM327 Bluetooth : détection des PID, vitesse, régime moteur, température liquide, carburant).

---

## Phase 1 (incluse)

### A) Android Auto (`CarHardwareManager`)
- Catégorie `androidx.car.app.category.IOT`
- `androidx.car.app.minCarApiLevel` = `3`
- Listeners lecture seule :
  - `addEnergyLevelListener` → niveau de carburant (`%`), réserve basse, autonomie (`km`)
  - `addSpeedListener` → vitesse affichée et vitesse brute (`km/h`)
  - `addMileageListener` → kilométrage / odomètre (`km`)
- Vérification systématique de `CarValue.status` (`STATUS_SUCCESS`, `STATUS_UNIMPLEMENTED`, `STATUS_UNAVAILABLE`, `STATUS_UNKNOWN`).
- Permissions déclarées (même préfixe) :
  - `com.google.android.gms.permission.CAR_FUEL`
  - `com.google.android.gms.permission.CAR_SPEED`
  - `com.google.android.gms.permission.CAR_MILEAGE`

### B) Application téléphone
- **Direct** : compteur vitesse et jauge carburant inspirés du Virtual Cockpit Škoda, autonomie, odomètre, enregistrement de trajet en 1 clic, sélecteur `Android Auto / Simulation / OBD-II`.
- **Trajets** : début, fin, durée, distance, vitesse moyenne, variation de carburant (`%`), suppression confirmée, export CSV.
- **Pleins & Graphiques** : saisie manuelle (litres, prix total en **MAD**, kilométrage, plein complet ou partiel), calcul automatique `L/100 km`, `MAD/km`, `MAD/L`, graphiques mensuels (dépenses MAD et consommation L/100 km), export CSV.
- **Diagnostic** : état des 3 permissions `CAR_*`, statut `CarValue.status` en direct pour chaque donnée, thème sombre/clair, journal d'événements horodaté avec export CSV.

### Export CSV
- Encodage UTF-8 avec BOM et séparateur `;` (compatible Excel FR).
- Partage via `FileProvider` (aucune permission de stockage large demandée).

---

## Phase 2 (à la demande)

Implémentation de `Obd2VehicleDataSource` pour adaptateur **ELM327 Bluetooth** :
- Découverte et lecture des PID supportés (`0100`, etc.)
- Vitesse (`010D`), régime moteur (`010C`), température liquide de refroidissement (`0105`), niveau carburant (`012F`) si supporté par le calculateur.

---

## Compilation et tests

```bash
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
```

Un workflow GitHub Actions (`.github/workflows/android-ci.yml`) exécute automatiquement la compilation et les tests unitaires à chaque push / pull request.

---

## Checklist de test dans la Škoda Octavia 2020 (Android Auto)

1. Installer l'APK sur le téléphone et autoriser les sources inconnues dans les paramètres développeur d'Android Auto si testé hors Play Store.
2. Brancher le téléphone à la voiture (USB ou sans fil) et lancer **OctaviaData** sur l'écran multimédia.
3. Accepter la demande des 3 permissions (`CAR_FUEL`, `CAR_SPEED`, `CAR_MILEAGE`) via le bouton **Autoriser** sur l'écran voiture.
4. Vérifier dans **Diagnostic** (voiture et téléphone) le `CarValue.status` de chaque donnée :
   - Carburant (`%`) et réserve basse
   - Autonomie restante (`km`)
   - Vitesse affichée et vitesse brute (`km/h`) en roulant prudemment
   - Kilométrage / odomètre (`km`)
5. Noter les données qui remontent `STATUS_UNIMPLEMENTED` ou `STATUS_UNAVAILABLE` (certaines Škoda/VAG ne partagent pas toutes les valeurs via Android Auto selon la version du MIB3 — dans ce cas, la Phase 2 ELM327 prendra le relais).
6. Démarrer puis arrêter un court trajet depuis l'onglet **Direct**, puis vérifier son enregistrement dans **Trajets** et tester l'export CSV.
