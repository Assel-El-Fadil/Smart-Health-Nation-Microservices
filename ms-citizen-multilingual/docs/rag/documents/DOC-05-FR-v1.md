# Abonnements et notifications

L'abonnement aux alertes est disponible depuis la page « Alertes » du portail. Un bouton « M'abonner aux alertes » ouvre le formulaire ; il reste visible même quand aucune alerte n'est publiée.

## Les canaux disponibles

Quatre canaux sont proposés : web, SMS, e-mail et notification push.

Le canal web ne demande aucune coordonnée : la notification s'affiche dans le portail, dans la rubrique « Mes notifications ». Les canaux SMS, e-mail et push demandent une coordonnée (numéro ou adresse) qui est utilisée pour le canal choisi.

## Comment s'abonner

Dans le formulaire, le citoyen choisit :

- sa zone, dans la liste de démonstration de six provinces proposée par le portail (Tétouan, Rabat, Casablanca, Fès, Marrakech, Tanger) ; cette liste est un catalogue de démonstration, pas la liste officielle de Pharmacy Sentinel ;
- la langue de réception, qui reprend par défaut la langue du portail ;
- le canal, puis la coordonnée correspondante pour SMS, e-mail ou push.

Il valide avec le bouton « Confirmer l'abonnement ». Un seul envoi est possible pendant le traitement. En cas d'erreur, ses choix restent en place pour réessayer.

Après validation, la confirmation rappelle la zone, la langue et le canal, et affiche le statut renvoyé par le serveur.

## Ce qui se passe après l'abonnement

Le statut dépend du canal choisi, et c'est le serveur qui le fixe :

- **Web** : l'abonnement est créé directement au statut « actif » (ACTIVE), car ce canal ne demande aucune coordonnée à vérifier. La confirmation affiche « Abonnement actif. » et la rubrique « Mon abonnement » reprend ce statut.
- **SMS, e-mail et notification push** : l'abonnement est créé avec le statut « en attente de vérification » (PENDING_VERIFICATION). La vérification de la coordonnée n'étant pas encore branchée, il reste en attente et ne reçoit aucune notification.

Le portail n'affiche que le statut renvoyé par le serveur, jamais un statut deviné dans le navigateur.

L'abonnement reste associé à ce navigateur : après un rechargement de la page, la rubrique « Mon abonnement » le retrouve. Chaque citoyen ne voit que ses propres abonnements et ses propres notifications.

## Comment se désabonner

La rubrique « Mon abonnement » affiche la zone, la langue, le canal et le statut de l'abonnement en cours. Le bouton « Se désabonner » supprime cet abonnement après confirmation, et l'affichage se met à jour une fois la suppression confirmée par le serveur.

## Ce qui est envoyé

Aucun message n'est réellement envoyé aujourd'hui. Les envois sont simulés : le système enregistre l'événement, mais aucun SMS, aucun e-mail et aucune notification push n'arrive sur un téléphone ou une boîte mail.

Une notification web apparaît dans « Mes notifications » avec la mention « Simulé ». Les événements des autres canaux sont eux aussi marqués comme simulés.

## Les alertes qui déclenchent une notification

Une notification n'est créée que pour un abonnement actif dont la zone correspond à l'alerte traitée. Un abonnement encore en attente de vérification est donc exclu de la distribution, quelle que soit sa zone. Une alerte d'une autre zone ne crée aucune notification. Une alerte non validée ne crée aucune notification. Rejouer la même alerte ne crée pas de doublon, et un abonnement supprimé ne reçoit plus de notification.

Tant que la liaison avec Pharmacy Sentinel n'est pas activée, aucune alerte réelle n'est reçue. La carte « Démo — alerte simulée » de la page Alertes permet de générer une alerte test pour la zone de l'abonnement, clairement identifiée comme synthétique et simulée.
