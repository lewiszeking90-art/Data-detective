# Data Detective — Android natif, structure plate

Tous les fichiers du projet sont à la racine, sauf le workflow GitHub Actions dans `.github/workflows/build.yml`.

## Compilation
1. Décompresse l'archive.
2. Envoie tous les fichiers et le dossier `.github` à la racine d'un dépôt GitHub.
3. Ouvre l'onglet Actions et lance **Build Data Detective APK**.
4. Télécharge l'artifact **Data-Detective-debug**, puis décompresse-le pour récupérer `app-debug.apk`.

## Première utilisation
Ouvre l'application, appuie sur le bouton d'autorisation, puis autorise Data Detective dans l'écran Android « Accès aux données d'utilisation ».

## Limites
Les chiffres sont les statistiques exposées par Android par UID, cumulées depuis minuit. Ils ne constituent pas une capture de chaque paquet en direct. La ventilation Wi-Fi/mobile et la disponibilité par application dépendent de la version Android, du constructeur et des restrictions système. Cette version ne lit pas le contenu du trafic chiffré.
