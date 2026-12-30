# DARKO GPS — Android ARM64

Prototype open source de navigation Android inspiré de l'interface fournie.

## Inclus
- Carte vectorielle MapLibre avec style OpenFreeMap.
- Position GPS et vitesse en km/h.
- Recherche d'adresse via Nominatim.
- Calcul et tracé d'un itinéraire voiture via OSRM.
- Interface mobile avec barre de recherche et panneau inférieur.
- APK ciblé uniquement sur `arm64-v8a`.

## Compilation
GitHub Actions compile l'application à chaque push sur `main`.
Le résultat se trouve dans Actions > Build DARKO GPS ARM64 APK > Artifacts.

## Services et licences
- MapLibre Native : BSD-2-Clause.
- OpenStreetMap : données ODbL ; attribution affichée sur la carte.
- OpenFreeMap : service de tuiles/styles communautaire ; vérifier ses conditions avant un déploiement public.
- Nominatim public : recherche déclenchée par l'utilisateur, User-Agent identifié, usage limité et mise en cache recommandée.
- OSRM public demo : uniquement pour tests/démonstration, sans garantie de disponibilité.

## Limites
Cette version initiale ne fournit pas encore le guidage vocal tour par tour, les cartes hors ligne, le trafic temps réel, les alertes communautaires, ni le modèle de voiture 3D.
