-- MySQL dump 10.13  Distrib 26.10.0, for Win64 (x86_64)
--
-- Host: 127.0.0.1    Database: mysterycity
-- ------------------------------------------------------
-- Server version	26.10.0

/*!40101 SET @OLD_CHARACTER_SET_CLIENT=@@CHARACTER_SET_CLIENT */;
/*!40101 SET @OLD_CHARACTER_SET_RESULTS=@@CHARACTER_SET_RESULTS */;
/*!40101 SET @OLD_COLLATION_CONNECTION=@@COLLATION_CONNECTION */;
/*!50503 SET NAMES utf8mb4 */;
/*!40103 SET @OLD_TIME_ZONE=@@TIME_ZONE */;
/*!40103 SET TIME_ZONE='+00:00' */;
/*!40014 SET @OLD_UNIQUE_CHECKS=@@UNIQUE_CHECKS, UNIQUE_CHECKS=0 */;
/*!40014 SET @OLD_FOREIGN_KEY_CHECKS=@@FOREIGN_KEY_CHECKS, FOREIGN_KEY_CHECKS=0 */;
/*!40101 SET @OLD_SQL_MODE=@@SQL_MODE, SQL_MODE='NO_AUTO_VALUE_ON_ZERO' */;
/*!40111 SET @OLD_SQL_NOTES=@@SQL_NOTES, SQL_NOTES=0 */;
SET @MYSQLDUMP_TEMP_LOG_BIN = @@SESSION.SQL_LOG_BIN;
SET @@SESSION.SQL_LOG_BIN= 0;

--
-- GTID state at the beginning of the backup 
--

SET @@GLOBAL.GTID_PURGED=/*!80000 '+'*/ '25b80f63-e421-11f1-9e27-0068eb921589:1-12520';

--
-- Table structure for table `attempt_answers`
--

DROP TABLE IF EXISTS `attempt_answers`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `attempt_answers` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `answered_at` datetime(6) NOT NULL,
  `correctAnswer` varchar(255) NOT NULL,
  `isCorrect` bit(1) NOT NULL,
  `pointsEarned` int NOT NULL,
  `time_taken` int DEFAULT NULL,
  `userAnswer` text NOT NULL,
  `attempt_id` bigint NOT NULL,
  `question_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  KEY `FKavv284fkl3ovi7iw1rhb2svhj` (`attempt_id`),
  KEY `FK25c079ncy1idc9r4fj4ug6t6f` (`question_id`),
  CONSTRAINT `FK25c079ncy1idc9r4fj4ug6t6f` FOREIGN KEY (`question_id`) REFERENCES `questions` (`id`),
  CONSTRAINT `FKavv284fkl3ovi7iw1rhb2svhj` FOREIGN KEY (`attempt_id`) REFERENCES `attempts` (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=286 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `attempt_answers`
--

LOCK TABLES `attempt_answers` WRITE;
/*!40000 ALTER TABLE `attempt_answers` DISABLE KEYS */;
/*!40000 ALTER TABLE `attempt_answers` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `attempts`
--

DROP TABLE IF EXISTS `attempts`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `attempts` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `completed` bit(1) NOT NULL,
  `completed_at` datetime(6) DEFAULT NULL,
  `correctAnswers` int NOT NULL,
  `passed` bit(1) NOT NULL,
  `score` int NOT NULL,
  `started_at` datetime(6) NOT NULL,
  `timeTaken` int NOT NULL,
  `totalQuestions` int NOT NULL,
  `xpEarned` int NOT NULL,
  `challenge_id` bigint NOT NULL,
  `user_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  KEY `FKee3qonm79vh1ioi3aqgo3govt` (`challenge_id`),
  KEY `FK9ajal069gdogf73v6rl1ic0bc` (`user_id`),
  CONSTRAINT `FK9ajal069gdogf73v6rl1ic0bc` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`),
  CONSTRAINT `FKee3qonm79vh1ioi3aqgo3govt` FOREIGN KEY (`challenge_id`) REFERENCES `challenges` (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=1609 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `attempts`
--

LOCK TABLES `attempts` WRITE;
/*!40000 ALTER TABLE `attempts` DISABLE KEYS */;
/*!40000 ALTER TABLE `attempts` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `blocage_admin`
--

DROP TABLE IF EXISTS `blocage_admin`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `blocage_admin` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) NOT NULL,
  `game` varchar(30) NOT NULL,
  `user_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKf081ptoqrf7j4jthgi78y097l` (`user_id`,`game`),
  CONSTRAINT `FKm3ocpwpworkxo6otju0hunn3i` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=57 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `blocage_admin`
--

LOCK TABLES `blocage_admin` WRITE;
/*!40000 ALTER TABLE `blocage_admin` DISABLE KEYS */;
/*!40000 ALTER TABLE `blocage_admin` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `challenges`
--

DROP TABLE IF EXISTS `challenges`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `challenges` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `active` bit(1) NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `description` varchar(1000) DEFAULT NULL,
  `level` int NOT NULL,
  `location` enum('ARENE','BIBLIOTHEQUE','FORET','LABORATOIRE') NOT NULL,
  `maxPlayers` int NOT NULL,
  `minPlayers` int NOT NULL,
  `sortOrder` int NOT NULL,
  `timeLimit` int NOT NULL,
  `title` varchar(200) NOT NULL,
  `type` enum('ARENA','ENIGME','ESCAPE_ROOM','MEMORY','QUIZ','TRAITOR') NOT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  `xpReward` int NOT NULL,
  `passingScore` int NOT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=52 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `challenges`
--

LOCK TABLES `challenges` WRITE;
/*!40000 ALTER TABLE `challenges` DISABLE KEYS */;
INSERT INTO `challenges` VALUES (1,_binary '','2026-12-11 14:39:19.000000','Quiz de culture générale',1,'BIBLIOTHEQUE',1,1,1,30,'Quiz Culture G','QUIZ','2026-12-26 07:51:24.665828',50,30),(2,_binary '','2026-12-11 14:56:50.000000','Jeu de mémoire dans la forêt',1,'FORET',1,1,2,60,'Memory Forêt','MEMORY','2026-12-26 10:44:36.252746',40,30),(3,_binary '','2026-12-11 14:56:50.000000','Énigmes logiques du laboratoire',1,'LABORATOIRE',1,1,3,60,'Objets Cachés & Puzzle','ENIGME','2026-12-11 14:56:50.000000',60,50),(6,_binary '','2026-12-12 19:25:40.819682','Jeu de réflexes chronométré : touchez les boucliers et cristaux, évitez les pièges en 30 secondes.',1,'ARENE',1,1,4,30,'Arène — Réflexes','ARENA','2026-12-12 19:25:40.819682',60,60);
/*!40000 ALTER TABLE `challenges` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `chat_messages`
--

DROP TABLE IF EXISTS `chat_messages`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `chat_messages` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) NOT NULL,
  `pseudo` varchar(100) NOT NULL,
  `session_code` varchar(100) NOT NULL,
  `text` varchar(600) NOT NULL,
  `user_id` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_chat_session` (`session_code`,`id`)
) ENGINE=InnoDB AUTO_INCREMENT=1243 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `chat_messages`
--

LOCK TABLES `chat_messages` WRITE;
/*!40000 ALTER TABLE `chat_messages` DISABLE KEYS */;
/*!40000 ALTER TABLE `chat_messages` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `deblocage_admin`
--

DROP TABLE IF EXISTS `deblocage_admin`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `deblocage_admin` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) NOT NULL,
  `game` varchar(30) NOT NULL,
  `user_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKsogd172blhoay4pm3jrqxsim9` (`user_id`,`game`),
  CONSTRAINT `FKcubc55i0rqxymlemlfinbayhf` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=91 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `deblocage_admin`
--

LOCK TABLES `deblocage_admin` WRITE;
/*!40000 ALTER TABLE `deblocage_admin` DISABLE KEYS */;
/*!40000 ALTER TABLE `deblocage_admin` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `enigmes`
--

DROP TABLE IF EXISTS `enigmes`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `enigmes` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `active` bit(1) NOT NULL,
  `clue_text` text,
  `created_at` datetime(6) NOT NULL,
  `description` text,
  `solution` text NOT NULL,
  `title` varchar(200) NOT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=37 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `enigmes`
--

LOCK TABLES `enigmes` WRITE;
/*!40000 ALTER TABLE `enigmes` DISABLE KEYS */;
INSERT INTO `enigmes` VALUES (1,_binary '\0','Compte les lettres de Mystery City.','2026-12-11 14:37:15.000000','Un coffre affiche 4 chiffres. Indice: la réponse est le nombre de lettres de \"Mystery City\" moins 2.','12','Code chiffres','2026-12-26 01:19:51.218388'),(2,_binary '\0','Un seul coffret dit faux.','2026-12-11 14:37:15.000000','Trois coffres : l\'or est dans celui qui ment. Le coffret A dit \"l\'or n\'est pas ici\", B dit \"l\'or est ici\", C dit \"l\'or n\'est pas dans B\". Un seul ment.','C','Énigme logique','2026-12-26 01:19:45.477749'),(3,_binary '\0','Animal + liquide = ville française.','2026-12-11 14:37:15.000000','Mon premier est un animal, mon second est un liquide, mon tout est une ville célèbre.','Lion + Eau = Lyon','Charade','2026-12-26 01:19:43.473175'),(4,_binary '\0','Le temps ne dépend pas du nombre de machines.','2026-12-11 14:37:15.000000','Si 3 machines fabriquent 3 objets en 3 minutes, combien de temps pour 100 machines et 100 objets ?','3','Calcul','2026-12-26 01:19:42.315849'),(5,_binary '\0','Objet domestique qui absorbe.','2026-12-11 14:37:15.000000','Je suis plein mais je n\'ai pas de trous. Qui suis-je ?','une éponge','Rébus','2026-12-26 07:32:20.257262'),(13,_binary '\0','Chaque nombre de la suite est obtenu en multipliant le précédent par un même chiffre.','2026-12-26 01:01:56.864025','Trouvez le nombre manquant dans cette suite logique découverte sur le mur : 2, 4, 8, 16, 32, ?','64','Le code du coffre-fort','2026-12-26 07:32:25.954539'),(14,_binary '\0','Ne cherchez pas un nombre, lisez simplement l\'heure indiquée par les aiguilles en lettres.','2026-12-26 01:01:56.864025','L\'horloge de la grand-salle est bloquée. La grande aiguille pointe sur le 12 et la petite sur le 8. Quel mot le mécanisme secret attend-il ?','Huit heures','L\'heure du crime','2026-12-26 03:01:29.316050'),(15,_binary '\0','Prenez la première lettre de chaque mot dans l\'ordre exact où ils sont cités.','2026-12-26 01:01:56.864025','Pour ouvrir la porte principale, assemblez les premières lettres de ces éléments : Lune, Ombre, Nuit, Étoile, Sol.','LONES','Les initiales du mystère','2026-12-26 03:01:30.626688'),(16,_binary '\0','La petite aiguille avance aussi pendant que la grande tourne. Calcule la position de chacune heure par heure.','2026-12-26 01:03:20.357234','Sur le cadran de la tour, les aiguilles bougent bizarrement. À 3h15, l\'angle formé est de 0 degré. À 6h30, quel est l\'angle exact entre la grande et la petite aiguille en degrés ?','15','L\'horloge de la place centrale','2026-12-26 07:26:39.270935'),(17,_binary '\0','Regarde l\'écart entre chaque nombre consécutif. Cet écart augmente régulièrement de 2 à chaque étape.','2026-12-26 01:03:20.357234','Le cadenas à rouleaux affiche une suite de nombres incompréhensible : 2, 6, 12, 20, 30, 42, ... Quel est le nombre suivant qui permettra d\'ouvrir ce fichu coffre ?','56','Le coffre du marchand véreux','2026-12-26 03:01:28.153124'),(18,_binary '\0','Ne cherchez pas une créature ou un objet physique, pensez plutôt à l\'orthographe des mots de l\'énigme.','2026-12-26 01:03:20.357234','Sur le mur suintant, on peut lire : \'Je commence la nuit, je finis le matin, et j\'apparais deux fois dans l\'année, mais jamais en un siècle.\' Qui suis-je ?','La lettre N','Le message gravé dans la crypte','2026-12-26 07:32:27.599946'),(19,_binary '\0','Observez comment chaque nombre est lié au précédent à chaque étape.','2026-12-26 01:20:00.755933','Sur le sol de la chambre froide, les dalles forment une suite logique : 2, 4, 8, 16, 32... Quel est le nombre inscrit sur la prochaine dalle pour déverrouiller la porte ?','64','La suite des pavés numériques','2026-12-26 07:26:34.643104'),(20,_binary '\0','Le chiffre romain VIII correspond aux heures et le III aux minutes, comptées par tranches de cinq.','2026-12-26 01:20:00.755933','L\'horloge du vieux clocher est bloquée. L\'aiguille des heures pointe sur le VIII et celle des minutes sur le III. Écrivez l\'heure exacte au format digital (HH:MM) pour libérer le mécanisme.','08:15','L\'heure du crime au beffroi','2026-12-26 07:26:33.427857'),(21,_binary '\0','Ne cherchez pas dans un livre, mais plutôt dans ce qui représente le monde entier en miniature.','2026-12-26 01:20:00.755933','Un parchemin indique : \'Je commence par M, finis par E, et contiens des milliers de lettres.\' Quel est cet objet mystérieux posé sur le bureau du maire ?','Une carte','Le coffre du cartographe','2026-12-26 07:26:32.378689'),(22,_binary '','Chaque engrenage adjacent tourne obligatoirement dans la direction opposée au précédent.','2026-12-26 05:25:42.798844','Sur ce panneau mural, trois engrenages s\'emboîtent. Le premier tourne dans le sens horaire, le deuxième anti-horaire. Dans quel sens tourne le troisième et dernier engrenage ?','Sens horaire','Les engrenages du vieux clocher','2026-12-26 05:25:42.798844'),(23,_binary '\0','Posez une équation simple où la somme fait 12 et la différence 4.','2026-12-26 05:25:42.798844','Dans la vitrine du musée, un rubis et une saphir pèsent ensemble 12 grammes. Le rubis pèse 4 grammes de plus que le saphir. Quel est le poids exact du rubis ?','8 grammes','Le poids des pierres précieuses','2026-12-26 08:40:11.814038'),(24,_binary '\0','Le motif se répète par cycles stricts de trois éléments.','2026-12-26 05:25:42.798844','Observez la frise ancienne : un soleil, une lune, une étoile, puis à nouveau un soleil, une lune, une étoile... Quel symbole logique complète cette séquence répétitive ?','Soleil','La fresque aux symboles manquants','2026-12-26 08:40:18.128426'),(25,_binary '','Chaque étape double la valeur de la précédente.','2026-12-26 05:25:42.798844','Quatre projecteurs s\'allument selon un code secret : 2 clignotements, puis 4, puis 8, puis 16. Combien de clignotements comptera logiquement la cinquième et dernière étape ?','32','Le message lumineux des projecteurs','2026-12-26 07:32:34.584894'),(26,_binary '','Reculez chaque lettre d\'un cran dans l\'alphabet pour retrouver le sens.','2026-12-26 05:25:42.798844','Ce carnet de contrebandier décale chaque lettre de l\'alphabet d\'un rang vers la avant. En suivant cette règle, que signifie le mot codé \'Bmcfl\' ?','Alibi','Le parchemin des lettres cryptées','2026-12-26 05:25:42.827628'),(27,_binary '','Additionnez et soustrayez les quarts de tour successifs par rapport à l\'orientation initiale.','2026-12-26 05:25:42.798844','Le capitaine est orienté vers l\'Est. Il effectue un quart de tour dans le sens anti-horaire, puis un demi-tour complet, et enfin trois quarts de tour dans le sens horaire. Où regarde-t-il ?','Sud','La boussole du vieux marin','2026-12-26 05:25:42.832618'),(28,_binary '','Un triangle a une somme d\'angles de 180 degrés. Multipliez par quatre pour trouver la somme totale cherchée.','2026-12-26 05:25:42.798844','Je suis le nombre de côtés d\'un polygone régulier dont la somme des angles intérieurs vaut exactement quatre fois celle d\'un triangle. Quel est mon nombre de côtés ?','10','L\'énigme des bâtisseurs de cathédrales','2026-12-26 08:24:43.207162'),(29,_binary '','Observez l\'écart grandissant entre chaque nombre : +4, +6, +8...','2026-12-26 07:25:56.538961','Sur le coffre, trois symboles sont gravés : 2, 6, 12, 20. Quel est le nombre suivant de cette suite logique ?','30','L\'ombre des chiffres','2026-12-26 08:24:44.375393'),(30,_binary '','Il s\'agit d\'une simple addition entre l\'année de naissance et le délai mentionné.','2026-12-26 07:25:56.538961','Dans la galerie, le portrait de l\'inventeur porte une plaque avec l\'année de sa naissance : 1885. Son invention est née exactement 25 ans plus tard. Quelle est cette année ?','1910','Le portrait oublié','2026-12-26 08:24:28.358213'),(31,_binary '','Le mot final combine les premières lettres des couleurs et le compte des lettres du mot \'Vert\'.','2026-12-26 07:25:56.538961','Quatre tableaux sont alignés : Rouge, Bleu, Jaune, Vert. Le code est l\'initiale de chaque couleur, dans l\'ordre de leur apparition, suivie du nombre de lettres de la dernière couleur.','RBJV5','Le code des couleurs','2026-12-26 08:24:33.463671'),(32,_binary '\0','Chaque nombre est le double du précédent.','2026-12-26 07:43:04.091083','Sur le mur, une suite logique est gravée : 2, 4, 8, 16, 32, ... Quel est le nombre suivant pour ouvrir le coffre ?','64','L\'ombre des chiffres','2026-12-26 08:38:10.332360'),(33,_binary '\0','Il s\'agit du célèbre acolyte de Sherlock Holmes.','2026-12-26 07:43:04.091083','Dans le hall, un tableau représente un célèbre détective à la pipe. Sous le cadre, une date est inscrite : 1887. Quel est le nom de son fidèle compagnon ?','Watson','Le portrait muet','2026-12-26 08:38:08.803154'),(34,_binary '\0','Associez chaque élément de la liste à sa couleur naturelle correspondante.','2026-12-26 07:43:04.091083','Quatre fils sortent d\'un boîtier : Rouge, Bleu, Jaune, Vert. L\'ordre est dicté par la lumière du phare : le ciel, puis l\'herbe, puis le soleil, puis le sang. Quel est le code couleur ?','Bleu Vert Jaune Rouge','Le code des couleurs','2026-12-26 08:40:18.836720'),(35,_binary '','Le cycle naturel débute lorsque la vie s\'éveille après le froid hivernal.','2026-12-26 12:15:01.523051','Quatre statues représentent les saisons : un bourgeon, un soleil, une feuille rousse et un flocon. Pour ouvrir la porte, placez-les dans l\'ordre chronologique de l\'année, en commençant par le renouveau.','Bourgeon, soleil, feuille, flocon','L\'ordre des saisons','2026-12-26 12:15:01.523051'),(36,_binary '','Ce qui est à droite dans le miroir devient la gauche dans la réalité.','2026-12-26 12:15:01.523051','Sur le mur, une plaque indique le mot suivant : \'SUOM\'. Pour déverrouiller le mécanisme, vous devez saisir le mot original en observant son reflet dans le miroir posé sur la table.','MOUS','Le miroir inversé','2026-12-26 12:15:01.586936');
/*!40000 ALTER TABLE `enigmes` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `escape_clues`
--

DROP TABLE IF EXISTS `escape_clues`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `escape_clues` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `clueOrder` int NOT NULL,
  `clueText` text NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `isRevealed` bit(1) NOT NULL,
  `revealed_at` datetime(6) DEFAULT NULL,
  `puzzle_id` bigint NOT NULL,
  `player_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  KEY `FK5hn4ct8nfts2h9epd7s94dyc6` (`puzzle_id`),
  KEY `FKrdojo5ruu4ri7t2dams4yinym` (`player_id`),
  CONSTRAINT `FK5hn4ct8nfts2h9epd7s94dyc6` FOREIGN KEY (`puzzle_id`) REFERENCES `escape_puzzles` (`id`),
  CONSTRAINT `FKrdojo5ruu4ri7t2dams4yinym` FOREIGN KEY (`player_id`) REFERENCES `users` (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=721 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `escape_clues`
--

LOCK TABLES `escape_clues` WRITE;
/*!40000 ALTER TABLE `escape_clues` DISABLE KEYS */;
/*!40000 ALTER TABLE `escape_clues` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `escape_puzzles`
--

DROP TABLE IF EXISTS `escape_puzzles`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `escape_puzzles` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) NOT NULL,
  `description` text,
  `puzzleOrder` int NOT NULL,
  `solution` text,
  `solved_at` datetime(6) DEFAULT NULL,
  `started_at` datetime(6) DEFAULT NULL,
  `status` enum('IN_PROGRESS','LOCKED','SKIPPED','SOLVED') NOT NULL,
  `time_limit` int DEFAULT NULL,
  `title` varchar(200) NOT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  `session_id` bigint NOT NULL,
  `wrong_attempts` int DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `FKaj8xeihe7lylpbljxshsvtb01` (`session_id`),
  CONSTRAINT `FKaj8xeihe7lylpbljxshsvtb01` FOREIGN KEY (`session_id`) REFERENCES `game_sessions` (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=649 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `escape_puzzles`
--

LOCK TABLES `escape_puzzles` WRITE;
/*!40000 ALTER TABLE `escape_puzzles` DISABLE KEYS */;
/*!40000 ALTER TABLE `escape_puzzles` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `feedbacks`
--

DROP TABLE IF EXISTS `feedbacks`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `feedbacks` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `comment` text,
  `created_at` datetime(6) NOT NULL,
  `feedbackType` enum('BUG_REPORT','GAME_RATING','GENERAL','SUGGESTION') NOT NULL,
  `gameMode` enum('COLLECTIVE','FRIENDS','SOLO') DEFAULT NULL,
  `isPublic` bit(1) NOT NULL,
  `rating` int DEFAULT NULL,
  `session_id` bigint DEFAULT NULL,
  `user_id` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `FK312drfl5lquu37mu4trk8jkwx` (`user_id`),
  CONSTRAINT `FK312drfl5lquu37mu4trk8jkwx` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`),
  CONSTRAINT `feedbacks_chk_1` CHECK (((`rating` >= 1) and (`rating` <= 5)))
) ENGINE=InnoDB AUTO_INCREMENT=30 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `feedbacks`
--

LOCK TABLES `feedbacks` WRITE;
/*!40000 ALTER TABLE `feedbacks` DISABLE KEYS */;
/*!40000 ALTER TABLE `feedbacks` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `game_sessions`
--

DROP TABLE IF EXISTS `game_sessions`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `game_sessions` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `consecutive_ties` int DEFAULT NULL,
  `created_at` datetime(6) NOT NULL,
  `current_phase` varchar(30) DEFAULT NULL,
  `currentRound` int NOT NULL,
  `debate_seconds` int DEFAULT NULL,
  `ended_at` datetime(6) DEFAULT NULL,
  `fill_with_bots` bit(1) DEFAULT NULL,
  `gameMode` enum('COLLECTIF','IA','SOLO') NOT NULL,
  `game_result` varchar(50) DEFAULT NULL,
  `gameType` enum('ENIGME','ESCAPE_ROOM','MEMORY','QUIZ','TRAITOR') NOT NULL,
  `isPublic` bit(1) NOT NULL,
  `maxPlayers` int NOT NULL,
  `minPlayers` int NOT NULL,
  `phase_ends_at` datetime(6) DEFAULT NULL,
  `sessionCode` varchar(100) NOT NULL,
  `started_at` datetime(6) DEFAULT NULL,
  `status` enum('CANCELLED','COMPLETED','FINISHED','IN_PROGRESS','LOBBY','RUNNING','WAITING') NOT NULL,
  `time_limit` int DEFAULT NULL,
  `totalRounds` int NOT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  `winner_side` varchar(50) DEFAULT NULL,
  `creator_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKfa8dyytvflnyukov5959kbkw9` (`sessionCode`),
  KEY `FKksc0npu9bjcgteqjoqqd5e5bj` (`creator_id`),
  CONSTRAINT `FKksc0npu9bjcgteqjoqqd5e5bj` FOREIGN KEY (`creator_id`) REFERENCES `users` (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=371 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `game_sessions`
--

LOCK TABLES `game_sessions` WRITE;
/*!40000 ALTER TABLE `game_sessions` DISABLE KEYS */;
/*!40000 ALTER TABLE `game_sessions` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `login_throttle`
--

DROP TABLE IF EXISTS `login_throttle`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `login_throttle` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `bloque_jusqu` bigint NOT NULL,
  `cle` varchar(200) NOT NULL,
  `debut` bigint NOT NULL,
  `echecs` int NOT NULL,
  `maj` bigint NOT NULL,
  `paliers` int NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKir35dpeexgm5pesv2d5rvpg9c` (`cle`)
) ENGINE=InnoDB AUTO_INCREMENT=217 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `login_throttle`
--

LOCK TABLES `login_throttle` WRITE;
/*!40000 ALTER TABLE `login_throttle` DISABLE KEYS */;
/*!40000 ALTER TABLE `login_throttle` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `notifications`
--

DROP TABLE IF EXISTS `notifications`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `notifications` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `actionUrl` varchar(500) DEFAULT NULL,
  `created_at` datetime(6) NOT NULL,
  `isRead` bit(1) NOT NULL,
  `message` text,
  `read_at` datetime(6) DEFAULT NULL,
  `title` varchar(200) NOT NULL,
  `type` enum('ADMIN_MESSAGE','CHALLENGE_COMPLETED','GAME_COMPLETED','GAME_INVITATION','GAME_STARTED','LEVEL_UP','LOCATION_UNLOCKED','NEW_HIGH_SCORE','SYSTEM','WELCOME','XP_GAINED') NOT NULL,
  `user_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  KEY `FK9y21adhxn0ayjhfocscqox7bh` (`user_id`),
  CONSTRAINT `FK9y21adhxn0ayjhfocscqox7bh` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=2835 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `notifications`
--

LOCK TABLES `notifications` WRITE;
/*!40000 ALTER TABLE `notifications` DISABLE KEYS */;
/*!40000 ALTER TABLE `notifications` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `objets_cache`
--

DROP TABLE IF EXISTS `objets_cache`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `objets_cache` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) NOT NULL,
  `emoji` varchar(32) NOT NULL,
  `nom` varchar(100) NOT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=62 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `objets_cache`
--

LOCK TABLES `objets_cache` WRITE;
/*!40000 ALTER TABLE `objets_cache` DISABLE KEYS */;
INSERT INTO `objets_cache` VALUES (1,'2026-12-26 02:10:10.291307','🧪','fiole'),(2,'2026-12-26 02:10:10.291307','⚗️','alambic'),(3,'2026-12-26 02:10:10.291307','🔬','microscope'),(5,'2026-12-26 02:10:10.291307','🦠','microbe'),(6,'2026-12-26 02:10:10.291307','💊','pilule'),(7,'2026-12-26 02:10:10.291307','🩺','stéthoscope'),(8,'2026-12-26 02:10:10.291307','🔭','télescope'),(9,'2026-12-26 02:10:10.291307','🧬','ADN'),(10,'2026-12-26 02:10:10.291307','🗝️','vieille clé'),(12,'2026-12-26 02:10:10.291307','🕷️','araignée'),(13,'2026-12-26 02:10:10.291307','🐀','souris'),(14,'2026-12-26 02:10:10.291307','🧀','fromage'),(15,'2026-12-26 02:10:10.291307','🧂','sel'),(16,'2026-12-26 02:10:10.291307','📓','cahier'),(17,'2026-12-26 02:10:10.291307','✏️','crayon'),(18,'2026-12-26 02:10:10.291307','🖊️','stylo'),(19,'2026-12-26 02:10:10.291307','📎','trombone'),(20,'2026-12-26 02:10:10.291307','🖇️','chaine');
/*!40000 ALTER TABLE `objets_cache` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `parametres_jeu`
--

DROP TABLE IF EXISTS `parametres_jeu`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `parametres_jeu` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `cle` varchar(80) NOT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  `valeur` bigint NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKigrktxfkjd61kuttp46ge0ymn` (`cle`)
) ENGINE=InnoDB AUTO_INCREMENT=16 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `parametres_jeu`
--

LOCK TABLES `parametres_jeu` WRITE;
/*!40000 ALTER TABLE `parametres_jeu` DISABLE KEYS */;
INSERT INTO `parametres_jeu` VALUES (1,'xp_escape_suivante','2026-12-11 14:49:53.070014',40),(2,'duree_debat','2026-12-12 03:17:19.432077',45),(4,'duree_investigation','2026-12-12 03:17:19.411092',45),(5,'duree_role_reveal','2026-12-12 03:17:19.419106',10),(6,'duree_vote','2026-12-25 15:01:16.439901',30),(7,'duree_instructions','2026-12-12 03:17:19.424416',20),(8,'duree_resultat','2026-12-12 03:17:19.428072',10),(9,'notif_rang_252','2026-12-25 23:06:02.497990',4),(10,'version_jeux_annoncee','2026-12-25 14:52:47.000000',1),(11,'notif_rang_257','2026-12-25 23:40:57.257867',3),(12,'alerte_note_solo','2026-12-26 05:25:42.858640',20813),(13,'duree_escape',NULL,300),(14,'notif_rang_276','2026-12-26 10:32:14.134833',1),(15,'alerte_sys_api_500','2026-12-26 11:33:12.663965',20813);
/*!40000 ALTER TABLE `parametres_jeu` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `password_reset_tokens`
--

DROP TABLE IF EXISTS `password_reset_tokens`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `password_reset_tokens` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) NOT NULL,
  `expiresAt` datetime(6) NOT NULL,
  `tokenHash` varchar(64) NOT NULL,
  `used` bit(1) NOT NULL,
  `user_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  KEY `FKk3ndxg5xp6v7wd4gjyusp15gq` (`user_id`),
  CONSTRAINT `FKk3ndxg5xp6v7wd4gjyusp15gq` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=6 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `password_reset_tokens`
--

LOCK TABLES `password_reset_tokens` WRITE;
/*!40000 ALTER TABLE `password_reset_tokens` DISABLE KEYS */;
/*!40000 ALTER TABLE `password_reset_tokens` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `progression`
--

DROP TABLE IF EXISTS `progression`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `progression` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `completedChallenges` int NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `location` enum('ARENE','BIBLIOTHEQUE','FORET','LABORATOIRE') NOT NULL,
  `locationXp` int NOT NULL,
  `stars` int NOT NULL,
  `totalChallenges` int NOT NULL,
  `unlocked` bit(1) NOT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  `user_id` bigint NOT NULL,
  `bestScore` int NOT NULL,
  `rewardGiven` bit(1) NOT NULL,
  `status` enum('AVAILABLE','COMPLETED','LOCKED') NOT NULL,
  `challenge_id` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `FKl74555jub1ywfrf7aqw5uccfu` (`user_id`),
  KEY `FKe2n3sdtl29tga9rqfte93k5vc` (`challenge_id`),
  CONSTRAINT `FKe2n3sdtl29tga9rqfte93k5vc` FOREIGN KEY (`challenge_id`) REFERENCES `challenges` (`id`),
  CONSTRAINT `FKl74555jub1ywfrf7aqw5uccfu` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=1326 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `progression`
--

LOCK TABLES `progression` WRITE;
/*!40000 ALTER TABLE `progression` DISABLE KEYS */;
INSERT INTO `progression` VALUES (1200,9,'2026-12-24 23:40:12.341180','LABORATOIRE',678,0,1,_binary '','2026-12-25 23:06:02.464185',252,0,_binary '\0','LOCKED',NULL),(1201,3,'2026-12-24 23:40:12.354248','ARENE',278,0,1,_binary '','2026-12-25 19:18:51.819467',252,0,_binary '\0','LOCKED',NULL),(1206,9,'2026-12-25 11:46:06.120277','BIBLIOTHEQUE',260,0,1,_binary '','2026-12-25 22:48:46.264892',252,0,_binary '\0','LOCKED',NULL),(1207,1,'2026-12-25 11:46:06.130262','FORET',70,0,1,_binary '','2026-12-25 19:43:04.657876',252,0,_binary '\0','LOCKED',NULL),(1275,0,'2026-12-25 18:22:34.229150','BIBLIOTHEQUE',0,0,1,_binary '','2026-12-26 03:40:21.446593',256,50,_binary '','COMPLETED',1),(1289,0,'2026-12-25 19:18:51.847463','ARENE',0,0,0,_binary '','2026-12-25 19:18:51.854347',252,100,_binary '','COMPLETED',6),(1290,0,'2026-12-25 19:36:13.669470','BIBLIOTHEQUE',0,0,0,_binary '','2026-12-25 19:36:13.669470',252,30,_binary '','COMPLETED',1),(1291,0,'2026-12-25 19:36:13.669470','FORET',0,0,0,_binary '','2026-12-25 19:43:04.689977',252,0,_binary '','AVAILABLE',2),(1292,0,'2026-12-25 19:43:04.693136','LABORATOIRE',0,0,0,_binary '','2026-12-25 20:05:52.667322',252,50,_binary '','COMPLETED',3),(1302,0,'2026-12-26 00:50:50.642569','BIBLIOTHEQUE',0,0,0,_binary '','2026-12-26 00:50:50.647566',269,0,_binary '\0','AVAILABLE',1),(1304,4,'2026-12-26 03:40:21.378093','BIBLIOTHEQUE',160,0,1,_binary '','2026-12-26 13:48:55.068144',256,0,_binary '\0','LOCKED',NULL),(1305,0,'2026-12-26 03:40:21.398447','FORET',0,0,0,_binary '','2026-12-26 03:40:21.398447',256,0,_binary '\0','LOCKED',NULL),(1306,0,'2026-12-26 03:40:21.457727','FORET',0,0,0,_binary '','2026-12-26 03:40:21.460950',256,0,_binary '\0','AVAILABLE',2),(1307,3,'2026-12-26 03:42:24.645796','LABORATOIRE',177,0,1,_binary '\0','2026-12-26 05:15:15.448062',256,0,_binary '\0','LOCKED',NULL),(1308,0,'2026-12-26 03:42:24.654261','ARENE',0,0,0,_binary '','2026-12-26 03:42:24.654261',256,0,_binary '\0','LOCKED',NULL),(1309,0,'2026-12-26 03:42:24.662493','LABORATOIRE',0,0,0,_binary '','2026-12-26 04:26:44.970087',256,61,_binary '','COMPLETED',3),(1310,0,'2026-12-26 03:42:24.675495','ARENE',0,0,0,_binary '','2026-12-26 03:42:24.677522',256,0,_binary '\0','AVAILABLE',6),(1314,0,'2026-12-26 09:29:53.889454','BIBLIOTHEQUE',0,0,0,_binary '','2026-12-26 09:29:53.896684',274,0,_binary '\0','AVAILABLE',1);
/*!40000 ALTER TABLE `progression` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `questions`
--

DROP TABLE IF EXISTS `questions`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `questions` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `active` bit(1) NOT NULL,
  `category` enum('CULTURE','PAYS_DRAPEAUX','PROGRAMMATION','SCIENCES') NOT NULL,
  `correctAnswer` varchar(255) NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `difficulty` enum('EASY','HARD','MEDIUM') NOT NULL,
  `optionA` varchar(500) NOT NULL,
  `optionB` varchar(500) NOT NULL,
  `optionC` varchar(500) NOT NULL,
  `optionD` varchar(500) NOT NULL,
  `points` int NOT NULL,
  `questionText` text NOT NULL,
  `sortOrder` int NOT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  `challenge_id` bigint NOT NULL,
  `image_url` varchar(500) DEFAULT NULL,
  `option_images` text,
  `origine` enum('GENEREE_IA','MANUEL') DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `FKqhu4i4pycv6qymued3hbteoc6` (`challenge_id`),
  CONSTRAINT `FKqhu4i4pycv6qymued3hbteoc6` FOREIGN KEY (`challenge_id`) REFERENCES `challenges` (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=511 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `questions`
--

LOCK TABLES `questions` WRITE;
/*!40000 ALTER TABLE `questions` DISABLE KEYS */;
INSERT INTO `questions` VALUES (346,_binary '\0','PROGRAMMATION','A','2026-12-26 03:06:20.886750','MEDIUM','.java','.jv','.js','.class',10,'Quelle est l\'extension d\'un fichier source en Java ?',0,'2026-12-26 03:06:20.888789',1,NULL,NULL,'MANUEL'),(347,_binary '\0','PROGRAMMATION','B','2026-12-26 03:06:20.896877','MEDIUM','class','new','create','init',10,'Quel mot-clé permet de créer une instance de classe ?',0,'2026-12-26 03:06:20.896877',1,NULL,NULL,'MANUEL'),(348,_binary '\0','PROGRAMMATION','C','2026-12-26 03:06:20.907260','MEDIUM','int','boolean','String','char',10,'Quel type de données est utilisé pour stocker du texte ?',0,'2026-12-26 03:06:20.907260',1,NULL,NULL,'MANUEL'),(349,_binary '\0','PROGRAMMATION','A','2026-12-26 03:06:20.911303','MEDIUM','main()','init()','start()','run()',10,'Quelle méthode est le point d\'entrée d\'un programme Java ?',0,'2026-12-26 03:06:20.911303',1,NULL,NULL,'MANUEL'),(350,_binary '\0','PROGRAMMATION','B','2026-12-26 03:06:20.915338','MEDIUM','Just Visual Method','Java Virtual Machine','Java Very Mobile','Java Variable Memory',10,'Que signifie l\'acronyme JVM ?',0,'2026-12-26 03:06:20.915338',1,NULL,NULL,'MANUEL'),(351,_binary '\0','PAYS_DRAPEAUX','A','2026-12-26 03:40:21.284639','MEDIUM','Canada','Nouvelle-Zélande','Australie','Royaume-Uni',10,'À quel pays appartient ce drapeau ?',0,'2026-12-26 03:40:21.284639',1,'https://flagcdn.com/w320/ca.png',NULL,'MANUEL'),(352,_binary '\0','PAYS_DRAPEAUX','A','2026-12-26 03:40:21.299101','MEDIUM','Japon','Chine','Vietnam','Corée du Sud',10,'À quel pays appartient ce drapeau ?',0,'2026-12-26 03:40:21.299101',1,'https://flagcdn.com/w320/jp.png',NULL,'MANUEL'),(353,_binary '\0','PAYS_DRAPEAUX','B','2026-12-26 03:40:21.307235','MEDIUM','Uruguay','Brésil','Argentine','Colombie',10,'À quel pays appartient ce drapeau ?',0,'2026-12-26 03:40:21.307235',1,'https://flagcdn.com/w320/br.png',NULL,'MANUEL'),(354,_binary '\0','PAYS_DRAPEAUX','A','2026-12-26 03:40:21.314612','MEDIUM','France','Italie','Belgique','Irlande',10,'À quel pays appartient ce drapeau ?',0,'2026-12-26 03:40:21.314612',1,'https://flagcdn.com/w320/fr.png',NULL,'MANUEL'),(355,_binary '\0','PAYS_DRAPEAUX','D','2026-12-26 03:40:21.320710','MEDIUM','Autriche','Belgique','Pays-Bas','Allemagne',10,'À quel pays appartient ce drapeau ?',0,'2026-12-26 03:40:21.320710',1,'https://flagcdn.com/w320/de.png',NULL,'MANUEL'),(362,_binary '\0','SCIENCES','D','2026-12-26 05:31:40.179649','MEDIUM','La Terre','Vénus','Mars','Mercure',10,'Quelle est la planète la plus proche du Soleil ?',0,'2026-12-26 05:31:40.179649',1,NULL,NULL,'MANUEL'),(363,_binary '\0','SCIENCES','D','2026-12-26 05:31:40.200611','MEDIUM','9','7','10','8',10,'Combien de planètes composent notre système solaire ?',0,'2026-12-26 05:31:40.200611',1,NULL,NULL,'MANUEL'),(364,_binary '\0','SCIENCES','D','2026-12-26 05:31:40.208610','MEDIUM','La Voie lactée','La Galaxie du Triangle','Le Sombrero','Andromède',10,'Quelle est la galaxie spirale la plus proche de la nôtre ?',0,'2026-12-26 05:31:40.208610',1,NULL,NULL,'MANUEL'),(365,_binary '\0','SCIENCES','B','2026-12-26 05:31:40.211079','MEDIUM','La Terre','Le Soleil','Jupiter','Saturne',10,'Quel est le plus grand astre de notre système solaire ?',0,'2026-12-26 05:31:40.211079',1,NULL,NULL,'MANUEL'),(366,_binary '\0','SCIENCES','B','2026-12-26 05:31:40.219118','MEDIUM','Un satellite','Un météore','Une comète','Un astéroïde',10,'Comment appelle-t-on une étoile filante ?',0,'2026-12-26 05:31:40.219118',1,NULL,NULL,'MANUEL'),(367,_binary '\0','PAYS_DRAPEAUX','A','2026-12-26 05:39:30.638876','MEDIUM','Canada','Australie','Nouvelle-Zélande','Royaume-Uni',10,'Quel pays est représenté par ce drapeau national ?',0,'2026-12-26 05:39:30.638876',1,'https://flagcdn.com/w320/ca.png',NULL,'MANUEL'),(368,_binary '\0','PAYS_DRAPEAUX','B','2026-12-26 05:39:30.645869','MEDIUM','Irlande','France','Italie','Mexique',10,'À quel pays appartient ce drapeau tricolore ?',0,'2026-12-26 05:39:30.645869',1,'https://flagcdn.com/w320/fr.png',NULL,'MANUEL'),(369,_binary '\0','PAYS_DRAPEAUX','C','2026-12-26 05:39:30.655080','MEDIUM','Bolivie','Argentine','Brésil','Colombie',10,'Identifiez le pays correspondant à ce drapeau :',0,'2026-12-26 05:39:30.655080',1,'https://flagcdn.com/w320/br.png',NULL,'MANUEL'),(370,_binary '\0','PAYS_DRAPEAUX','D','2026-12-26 05:39:30.661077','MEDIUM','Corée du Sud','Chine','Vietnam','Japon',10,'Ce drapeau rouge et blanc caractérise quel État ?',0,'2026-12-26 05:39:30.661077',1,'https://flagcdn.com/w320/jp.png',NULL,'MANUEL'),(371,_binary '\0','PAYS_DRAPEAUX','D','2026-12-26 05:39:30.667074','MEDIUM','Mali','Cameroun','Sénégal','Ghana',10,'À quel pays associe-t-on ce drapeau aux couleurs panafricaines ?',0,'2026-12-26 05:39:30.667074',1,'https://flagcdn.com/w320/gh.png',NULL,'MANUEL'),(372,_binary '\0','PAYS_DRAPEAUX','B','2026-12-26 05:46:05.124931','MEDIUM','Royaume-Uni','Portugal','Grèce','Allemagne',10,'À quel pays appartient ce drapeau ?',0,'2026-12-26 05:46:05.124931',1,'https://flagcdn.com/w320/pt.png',NULL,'MANUEL'),(373,_binary '\0','PAYS_DRAPEAUX','B','2026-12-26 05:48:20.098395','MEDIUM','Brésil','Argentine','Colombie','Uruguay',10,'À quel pays appartient ce drapeau ?',0,'2026-12-26 05:48:20.098395',1,'https://flagcdn.com/w320/ar.png',NULL,'MANUEL'),(374,_binary '\0','PAYS_DRAPEAUX','C','2026-12-26 05:48:20.113378','MEDIUM','Chine','Vietnam','Japon','Corée du Sud',10,'À quel pays appartient ce drapeau ?',0,'2026-12-26 05:48:20.113378',1,'https://flagcdn.com/w320/jp.png',NULL,'MANUEL'),(375,_binary '\0','PAYS_DRAPEAUX','A','2026-12-26 05:48:20.121504','MEDIUM','Allemagne','Autriche','Pays-Bas','Belgique',10,'À quel pays appartient ce drapeau ?',0,'2026-12-26 05:48:20.121504',1,'https://flagcdn.com/w320/de.png',NULL,'MANUEL'),(376,_binary '\0','PAYS_DRAPEAUX','A','2026-12-26 05:48:20.141907','MEDIUM','Inde','Sri Lanka','Bangladesh','Pakistan',10,'À quel pays appartient ce drapeau ?',0,'2026-12-26 05:48:20.141907',1,'https://flagcdn.com/w320/in.png',NULL,'MANUEL'),(377,_binary '\0','PAYS_DRAPEAUX','B','2026-12-26 05:49:23.613021','MEDIUM','Séoul','Helsinki','Pretoria','Rabat',10,'Quelle est la capitale de ce pays ? (Finlande)',0,'2026-12-26 05:49:23.613021',1,NULL,NULL,'MANUEL'),(378,_binary '\0','PAYS_DRAPEAUX','B','2026-12-26 05:49:23.626109','MEDIUM','Madrid','Canberra','Oslo','Pretoria',10,'Donnez la capitale du pays suivant (Australie)',0,'2026-12-26 05:49:23.626109',1,NULL,NULL,'MANUEL'),(379,_binary '\0','PAYS_DRAPEAUX','C','2026-12-26 05:49:23.632110','MEDIUM','Athènes','New Delhi','Alger','Londres',10,'La capitale de ce pays est… (Algérie)',0,'2026-12-26 05:49:23.632110',1,NULL,NULL,'MANUEL'),(380,_binary '\0','PAYS_DRAPEAUX','A','2026-12-26 05:49:23.638133','MEDIUM','Tunis','Lisbonne','Amsterdam','Berne',10,'Où se trouve la capitale de ce pays ? (Tunisie)',0,'2026-12-26 05:49:23.638133',1,NULL,NULL,'MANUEL'),(381,_binary '\0','PAYS_DRAPEAUX','D','2026-12-26 05:49:23.645119','MEDIUM','Berne','Tokyo','Copenhague','Dakar',10,'Quelle est la capitale de ce pays ? (Sénégal)',0,'2026-12-26 05:49:23.646122',1,NULL,NULL,'MANUEL'),(382,_binary '\0','PAYS_DRAPEAUX','B','2026-12-26 06:00:48.297295','MEDIUM','Afrique','Océanie','Europe','Amérique',10,'Sur quel continent se situe ce pays ? (Australie)',0,'2026-12-26 06:00:48.297295',1,'https://flagcdn.com/w320/au.png',NULL,'MANUEL'),(383,_binary '\0','PAYS_DRAPEAUX','A','2026-12-26 06:00:48.304179','MEDIUM','Afrique','Amérique','Asie','Europe',10,'Ce pays se trouve sur quel continent ? (Kenya)',0,'2026-12-26 06:00:48.304179',1,'https://flagcdn.com/w320/ke.png',NULL,'MANUEL'),(384,_binary '\0','PAYS_DRAPEAUX','B','2026-12-26 06:00:48.309871','MEDIUM','Asie','Europe','Océanie','Afrique',10,'Dans quelle partie du monde est ce pays ? (Grèce)',0,'2026-12-26 06:00:48.309871',1,'https://flagcdn.com/w320/gr.png',NULL,'MANUEL'),(385,_binary '\0','PAYS_DRAPEAUX','A','2026-12-26 06:00:48.314479','MEDIUM','Asie','Europe','Amérique','Océanie',10,'Ce pays appartient à quel continent ? (Corée du Sud)',0,'2026-12-26 06:00:48.314479',1,'https://flagcdn.com/w320/kr.png',NULL,'MANUEL'),(386,_binary '\0','PAYS_DRAPEAUX','B','2026-12-26 06:00:48.318799','MEDIUM','Amérique','Afrique','Océanie','Asie',10,'Sur quel continent se situe ce pays ? (Maroc)',0,'2026-12-26 06:00:48.318799',1,'https://flagcdn.com/w320/ma.png',NULL,'MANUEL'),(462,_binary '','SCIENCES','B','2026-12-26 08:36:44.845131','MEDIUM','Le cœur','Les reins','Le foie','Les poumons',10,'Quel organe du corps humain filtre les déchets du sang ?',0,'2026-12-26 08:36:56.048988',1,NULL,NULL,'GENEREE_IA'),(463,_binary '','SCIENCES','A','2026-12-26 08:36:44.845131','MEDIUM','L\'ampère','Le watt','Le volt','L\'ohm',10,'Quelle unité mesure l\'intensité d\'un courant électrique ?',0,'2026-12-26 08:36:54.915677',1,NULL,NULL,'GENEREE_IA'),(464,_binary '','SCIENCES','B','2026-12-26 08:36:44.845131','MEDIUM','La germination','La photosynthèse','La pollinisation','La respiration',10,'Quel processus permet aux plantes de créer leur nourriture ?',0,'2026-12-26 08:36:53.782494',1,NULL,NULL,'GENEREE_IA'),(465,_binary '','SCIENCES','A','2026-12-26 08:36:44.845131','MEDIUM','8 minutes','1 heure','1 minute','8 secondes',10,'Combien de temps met la lumière du Soleil pour atteindre la Terre ?',0,'2026-12-26 08:36:52.608831',1,NULL,NULL,'GENEREE_IA'),(466,_binary '\0','SCIENCES','B','2026-12-26 08:37:05.123796','MEDIUM','Vénus','Mercure','Mars','Terre',10,'Quelle est la planète la plus proche du Soleil ?',0,'2026-12-26 08:37:22.327445',1,NULL,NULL,'GENEREE_IA'),(467,_binary '\0','SCIENCES','A','2026-12-26 08:37:05.123796','MEDIUM','Le cœur','Les poumons','Le cerveau','Le foie',10,'Quel organe du corps humain pompe le sang ?',0,'2026-12-26 08:37:22.327445',1,NULL,NULL,'GENEREE_IA'),(468,_binary '\0','SCIENCES','C','2026-12-26 08:37:05.123796','MEDIUM','Ozone','Or','Oxygène','Osmium',10,'Quel est l\'élément chimique représenté par le symbole O ?',0,'2026-12-26 08:37:22.327445',1,NULL,NULL,'GENEREE_IA'),(471,_binary '\0','PAYS_DRAPEAUX','B','2026-12-26 08:37:50.814965','MEDIUM','Argentine','Brésil','Colombie','Uruguay',10,'Quel pays possède ce drapeau ?',0,'2026-12-26 08:37:53.253345',1,'https://flagcdn.com/w320/br.png',NULL,'GENEREE_IA'),(472,_binary '\0','PAYS_DRAPEAUX','A','2026-12-26 08:37:50.814965','MEDIUM','France','Italie','Belgique','Irlande',10,'À quel pays correspond ce drapeau ?',0,'2026-12-26 08:37:53.253345',1,'https://flagcdn.com/w320/fr.png',NULL,'GENEREE_IA'),(473,_binary '\0','PAYS_DRAPEAUX','D','2026-12-26 08:37:50.814965','MEDIUM','Portugal','Grèce','Canada','Espagne',10,'De quel pays est ce drapeau ?',0,'2026-12-26 08:37:53.253345',1,'https://flagcdn.com/w320/es.png',NULL,'GENEREE_IA'),(474,_binary '\0','PROGRAMMATION','A','2026-12-26 08:49:18.709313','MEDIUM','final','static','private','abstract',10,'Quel mot-clé empêche une classe d\'être héritée ?',0,'2026-12-26 08:49:18.709313',1,NULL,NULL,'MANUEL'),(475,_binary '\0','PROGRAMMATION','A','2026-12-26 08:49:18.723503','MEDIUM','try-catch','for-each','switch-case','if-else',10,'Quelle structure de contrôle permet de traiter des exceptions ?',0,'2026-12-26 08:49:18.723503',1,NULL,NULL,'MANUEL'),(476,_binary '\0','PROGRAMMATION','A','2026-12-26 08:49:18.733180','MEDIUM','java.lang','java.util','java.io','java.net',10,'Quel package est importé automatiquement dans chaque programme Java ?',0,'2026-12-26 08:49:18.733180',1,NULL,NULL,'MANUEL'),(477,_binary '\0','PROGRAMMATION','D','2026-12-26 08:49:18.733180','MEDIUM','Polymorphisme','Surcharge','Héritage','Encapsulation',10,'Comment appelle-t-on le mécanisme masquant les détails d\'implémentation ?',0,'2026-12-26 08:49:18.733180',1,NULL,NULL,'MANUEL'),(478,_binary '\0','PROGRAMMATION','C','2026-12-26 08:49:18.747387','MEDIUM','compare()','===','==','equals()',10,'Quel opérateur est utilisé pour comparer deux valeurs primitives ?',0,'2026-12-26 08:49:18.747387',1,NULL,NULL,'MANUEL'),(484,_binary '\0','CULTURE','A','2026-12-26 09:21:56.040188','MEDIUM','Christophe Colomb','Vasco de Gama','Amerigo Vespucci','Fernand de Magellan',10,'Quel explorateur a découvert l\'Amérique en 1492 ?',0,'2026-12-26 09:22:11.807490',1,NULL,NULL,'GENEREE_IA'),(485,_binary '\0','CULTURE','B','2026-12-26 09:21:56.040188','MEDIUM','Milan','Rome','Venise','Florence',10,'Quelle est la capitale actuelle de l\'Italie ?',0,'2026-12-26 09:22:11.809321',1,NULL,NULL,'GENEREE_IA'),(486,_binary '','CULTURE','B','2026-12-26 09:21:56.040188','MEDIUM','Louis XVI','Louis XIV','Henri IV','François Ier',10,'Quel roi de France était surnommé le Roi-Soleil ?',0,'2026-12-26 09:23:03.153716',1,NULL,NULL,'GENEREE_IA'),(487,_binary '','CULTURE','A','2026-12-26 09:21:56.040188','MEDIUM','Océan Pacifique','Océan Arctique','Océan Atlantique','Océan Indien',10,'Quel est le plus grand océan de la planète Terre ?',0,'2026-12-26 09:23:04.328914',1,NULL,NULL,'GENEREE_IA'),(489,_binary '\0','PROGRAMMATION','D','2026-12-26 10:32:12.708360','MEDIUM','0','3.33','3','1',10,'Quel est le résultat de l\'opération 10 % 3 en Java ?',0,'2026-12-26 10:32:12.708360',1,NULL,NULL,'MANUEL'),(490,_binary '\0','PROGRAMMATION','B','2026-12-26 10:32:12.714357','MEDIUM','Liste chaînée','File','Pile','Tableau',10,'Quelle structure de données suit le principe \'Premier arrivé, premier sorti\' ?',0,'2026-12-26 10:32:12.714357',1,NULL,NULL,'MANUEL'),(491,_binary '\0','PROGRAMMATION','D','2026-12-26 10:41:11.108030','MEDIUM','add()','push()','insert()','append()',10,'Quelle méthode permet d\'ajouter un élément à la fin d\'une liste ?',0,'2026-12-26 10:41:11.108030',1,NULL,NULL,'MANUEL'),(492,_binary '\0','PROGRAMMATION','C','2026-12-26 10:41:11.116034','MEDIUM','//','/*','#','<!--',10,'Quel symbole est utilisé pour définir un commentaire sur une ligne ?',0,'2026-12-26 10:41:11.116034',1,NULL,NULL,'MANUEL'),(493,_binary '\0','PROGRAMMATION','C','2026-12-26 10:41:44.243182','MEDIUM','Une file d\'attente','Une liste chaînée','Une pile','Un arbre binaire',10,'Quelle structure de données suit le principe LIFO (Last In, First Out) ?',0,'2026-12-26 10:41:44.861681',1,NULL,NULL,'GENEREE_IA'),(494,_binary '\0','PROGRAMMATION','B','2026-12-26 10:41:44.243182','MEDIUM','private','final','static','abstract',10,'En Java, quel mot-clé empêche l\'héritage d\'une classe ?',0,'2026-12-26 10:41:44.863681',1,NULL,NULL,'GENEREE_IA'),(495,_binary '\0','PROGRAMMATION','C','2026-12-26 10:41:44.243182','MEDIUM','O(n)','O(1)','O(log n)','O(n log n)',10,'Quelle est la complexité temporelle optimale d\'une recherche dichotomique ?',0,'2026-12-26 10:41:44.864682',1,NULL,NULL,'GENEREE_IA'),(496,_binary '\0','PROGRAMMATION','C','2026-12-26 10:41:44.243182','MEDIUM','==','===','.equals()','match()',10,'Quel opérateur est utilisé pour comparer deux objets en Java ?',0,'2026-12-26 10:41:44.865687',1,NULL,NULL,'GENEREE_IA'),(497,_binary '\0','PROGRAMMATION','B','2026-12-26 10:41:44.243182','MEDIUM','while','do-while','foreach','for',10,'Quelle boucle est garantie de s\'exécuter au moins une fois ?',0,'2026-12-26 10:41:44.867681',1,NULL,NULL,'GENEREE_IA'),(498,_binary '\0','PROGRAMMATION','C','2026-12-26 10:44:26.845212','MEDIUM','static','const','final','void',10,'Quel mot-clé est utilisé en Java pour définir une constante dont la valeur ne change pas ?',0,'2026-12-26 10:44:26.845212',1,NULL,NULL,'MANUEL'),(499,_binary '\0','PROGRAMMATION','C','2026-12-26 13:18:42.493605','MEDIUM','static','readonly','final','const',10,'Quel mot-clé est utilisé pour déclarer une constante en Java ?',0,'2026-12-26 13:18:42.493605',1,NULL,NULL,'MANUEL'),(500,_binary '\0','PROGRAMMATION','C','2026-12-26 13:19:40.315918','MEDIUM','Queue','Map','Set','List',10,'Quelle interface de la bibliothèque Java Collections n\'autorise aucun élément en double ?',0,'2026-12-26 13:19:40.315918',1,NULL,NULL,'MANUEL'),(501,_binary '\0','PAYS_DRAPEAUX','C','2026-12-26 13:48:54.811694','MEDIUM','Liban','Suisse','Canada','États-Unis',10,'Le drapeau arborant une feuille d\'érable rouge est celui de quel pays ?',0,'2026-12-26 13:48:54.811694',1,'https://flagcdn.com/w320/ca.png',NULL,'MANUEL'),(502,_binary '\0','PAYS_DRAPEAUX','B','2026-12-26 13:48:54.831027','MEDIUM','Suède','Finlande','Grèce','Islande',10,'Quel État est représenté par ce drapeau composé d\'une croix blanche sur fond bleu ?',0,'2026-12-26 13:48:54.831027',1,'https://flagcdn.com/w320/fi.png',NULL,'MANUEL'),(503,_binary '\0','PAYS_DRAPEAUX','A','2026-12-26 13:48:54.836818','MEDIUM','Argentine','Paraguay','Chili','Uruguay',10,'Ce drapeau bleu, blanc et rouge avec un soleil central appartient à quel pays ?',0,'2026-12-26 13:48:54.836818',1,'https://flagcdn.com/w320/ar.png',NULL,'MANUEL'),(504,_binary '\0','PAYS_DRAPEAUX','C','2026-12-26 13:48:54.840920','MEDIUM','Liban','Suisse','Canada','États-Unis',10,'Le drapeau arborant une feuille d\'érable rouge est celui de quel pays ?',0,'2026-12-26 13:48:54.840920',1,'https://flagcdn.com/w320/ca.png',NULL,'MANUEL'),(505,_binary '\0','PAYS_DRAPEAUX','D','2026-12-26 13:48:54.843967','MEDIUM','Bolivie','Équateur','Venezuela','Colombie',10,'À quel pays correspond ce drapeau à bandes horizontales jaune, bleu et rouge ?',0,'2026-12-26 13:48:54.843967',1,'https://flagcdn.com/w320/co.png',NULL,'MANUEL'),(506,_binary '\0','PAYS_DRAPEAUX','A','2026-12-26 13:48:54.849140','MEDIUM','Turquie','Tunisie','Pakistan','Libye',10,'Quel pays possède ce drapeau avec un croissant et une étoile blancs sur fond rouge ?',0,'2026-12-26 13:48:54.849140',1,'https://flagcdn.com/w320/tr.png',NULL,'MANUEL'),(507,_binary '\0','PAYS_DRAPEAUX','B','2026-12-26 13:48:54.971867','MEDIUM','Suède','Finlande','Grèce','Islande',10,'Quel État est représenté par ce drapeau composé d\'une croix blanche sur fond bleu ?',0,'2026-12-26 13:48:54.971867',1,'https://flagcdn.com/w320/fi.png',NULL,'MANUEL'),(508,_binary '\0','PAYS_DRAPEAUX','A','2026-12-26 13:48:54.978657','MEDIUM','Argentine','Paraguay','Chili','Uruguay',10,'Ce drapeau bleu, blanc et rouge avec un soleil central appartient à quel pays ?',0,'2026-12-26 13:48:54.978657',1,'https://flagcdn.com/w320/ar.png',NULL,'MANUEL'),(509,_binary '\0','PAYS_DRAPEAUX','D','2026-12-26 13:48:54.978657','MEDIUM','Bolivie','Équateur','Venezuela','Colombie',10,'À quel pays correspond ce drapeau à bandes horizontales jaune, bleu et rouge ?',0,'2026-12-26 13:48:54.978657',1,'https://flagcdn.com/w320/co.png',NULL,'MANUEL'),(510,_binary '\0','PAYS_DRAPEAUX','A','2026-12-26 13:48:54.989440','MEDIUM','Turquie','Tunisie','Pakistan','Libye',10,'Quel pays possède ce drapeau avec un croissant et une étoile blancs sur fond rouge ?',0,'2026-12-26 13:48:54.989440',1,'https://flagcdn.com/w320/tr.png',NULL,'MANUEL');
/*!40000 ALTER TABLE `questions` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `session_players`
--

DROP TABLE IF EXISTS `session_players`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `session_players` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `displayName` varchar(100) DEFAULT NULL,
  `excluded_round` int DEFAULT NULL,
  `investigations_used` int DEFAULT NULL,
  `isAlive` bit(1) NOT NULL,
  `isBot` bit(1) NOT NULL,
  `isEliminated` bit(1) NOT NULL,
  `isReady` bit(1) NOT NULL,
  `joined_at` datetime(6) NOT NULL,
  `last_investigation_round` bigint DEFAULT NULL,
  `left_at` datetime(6) DEFAULT NULL,
  `role` enum('CITIZEN','DETECTIVE','PLAYER','TRAITOR') DEFAULT NULL,
  `score` int NOT NULL,
  `status` enum('ALIVE','EXCLUDED','LEFT','REPLACED_BY_BOT') DEFAULT NULL,
  `xpEarned` int NOT NULL,
  `session_id` bigint NOT NULL,
  `player_id` bigint DEFAULT NULL,
  `mission` varchar(500) DEFAULT NULL,
  `mission_task` text,
  PRIMARY KEY (`id`),
  KEY `FKrg4a1wqf3q8tvr2a0buwrp4h8` (`session_id`),
  KEY `FKgxxc6yvd7eu3sn2e03gih2f75` (`player_id`),
  CONSTRAINT `FKgxxc6yvd7eu3sn2e03gih2f75` FOREIGN KEY (`player_id`) REFERENCES `users` (`id`),
  CONSTRAINT `FKrg4a1wqf3q8tvr2a0buwrp4h8` FOREIGN KEY (`session_id`) REFERENCES `game_sessions` (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=1929 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `session_players`
--

LOCK TABLES `session_players` WRITE;
/*!40000 ALTER TABLE `session_players` DISABLE KEYS */;
/*!40000 ALTER TABLE `session_players` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `traitor_rounds`
--

DROP TABLE IF EXISTS `traitor_rounds`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `traitor_rounds` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) NOT NULL,
  `discussion_duration` int DEFAULT NULL,
  `discussion_end` datetime(6) DEFAULT NULL,
  `discussion_start` datetime(6) DEFAULT NULL,
  `ended_at` datetime(6) DEFAULT NULL,
  `excluded_player_id` bigint DEFAULT NULL,
  `investigations_used` int DEFAULT NULL,
  `is_tie` bit(1) DEFAULT NULL,
  `roundNumber` int NOT NULL,
  `started_at` datetime(6) DEFAULT NULL,
  `status` enum('COMPLETED','DISCUSSION','SKIPPED','VOTING') NOT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  `vote_duration` int DEFAULT NULL,
  `vote_end` datetime(6) DEFAULT NULL,
  `vote_start` datetime(6) DEFAULT NULL,
  `session_id` bigint NOT NULL,
  `vote_attempts` int DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `FK2wr0op8x51ncy1rwm29i60r7w` (`session_id`),
  CONSTRAINT `FK2wr0op8x51ncy1rwm29i60r7w` FOREIGN KEY (`session_id`) REFERENCES `game_sessions` (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=273 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `traitor_rounds`
--

LOCK TABLES `traitor_rounds` WRITE;
/*!40000 ALTER TABLE `traitor_rounds` DISABLE KEYS */;
/*!40000 ALTER TABLE `traitor_rounds` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `traitor_votes`
--

DROP TABLE IF EXISTS `traitor_votes`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `traitor_votes` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `cast_at` datetime(6) NOT NULL,
  `target_player_id` bigint DEFAULT NULL,
  `round_id` bigint NOT NULL,
  `voter_player_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKrwyohbphidv3162m2j8mgg8lc` (`round_id`,`voter_player_id`),
  KEY `FKiyh2y2n8bym1iu63xe7jfjsor` (`target_player_id`),
  KEY `FKmrodnhkdq6umu7s1w8gp0ssl6` (`voter_player_id`),
  CONSTRAINT `FK7rabtyv9skck2uf3rma6xnc9h` FOREIGN KEY (`round_id`) REFERENCES `traitor_rounds` (`id`),
  CONSTRAINT `FKiyh2y2n8bym1iu63xe7jfjsor` FOREIGN KEY (`target_player_id`) REFERENCES `session_players` (`id`),
  CONSTRAINT `FKmrodnhkdq6umu7s1w8gp0ssl6` FOREIGN KEY (`voter_player_id`) REFERENCES `session_players` (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=1001 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `traitor_votes`
--

LOCK TABLES `traitor_votes` WRITE;
/*!40000 ALTER TABLE `traitor_votes` DISABLE KEYS */;
/*!40000 ALTER TABLE `traitor_votes` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `users`
--

DROP TABLE IF EXISTS `users`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `users` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `active` bit(1) NOT NULL,
  `completedChallenges` int NOT NULL,
  `correctAnswers` int NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `currentStreak` int NOT NULL,
  `email` varchar(100) NOT NULL,
  `last_login` datetime(6) DEFAULT NULL,
  `level` int NOT NULL,
  `light_mode` bit(1) DEFAULT NULL,
  `maxStreak` int NOT NULL,
  `password` varchar(255) NOT NULL,
  `provider` varchar(20) DEFAULT NULL,
  `providerId` varchar(255) DEFAULT NULL,
  `role` enum('ADMIN','USER') NOT NULL,
  `totalAttempts` int NOT NULL,
  `totalXp` int NOT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  `username` varchar(50) NOT NULL,
  `facebookId` varchar(64) DEFAULT NULL,
  `googleId` varchar(64) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UK6dotkott2kjsp8vw4d0m25fb7` (`email`),
  UNIQUE KEY `UKr43af9ap4edm43mmtq01oddj6` (`username`)
) ENGINE=InnoDB AUTO_INCREMENT=280 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `users`
--

LOCK TABLES `users` WRITE;
/*!40000 ALTER TABLE `users` DISABLE KEYS */;
INSERT INTO `users` VALUES (252,_binary '',22,22,'2026-12-24 23:08:36.563865',0,'nadia@rh.ma','2026-12-27 15:11:30.771881',2,_binary '\0',8,'65536:1eda6b1af81d5d5c8efc02a0b6dc2a2b:c40dd159d7b25a64f31e6cc1c9d213968d5127f1d8a98575a3fe6f41556568ca','LOCAL',NULL,'USER',32,89,'2026-12-27 15:11:30.774880','ahmed',NULL,NULL),(256,_binary '',7,7,'2026-12-25 15:01:41.929372',1,'ENSIASD@admin.com','2026-12-27 15:11:30.077274',3,_binary '\0',2,'65536:4626812f9c417eca9b10808279662674:5d095c91c8bf273323d360908d1a6fed1be22d507440d0262b6405e3aba13746','LOCAL',NULL,'ADMIN',26,725,'2026-12-27 15:11:30.196827','ENSIASD_admin',NULL,NULL),(269,_binary '',0,0,'2026-12-26 00:50:50.616821',0,'ensiasd@joueur.com','2026-12-27 15:11:30.539192',2,_binary '\0',0,'65536:d09731ad3857c1f18cc551503d0d9767:3813fb5ab4196af6036eb0f5ebfbb72230b36bd9d88cf76ba5f7ee632dd92fd0','LOCAL',NULL,'USER',2,0,'2026-12-27 15:11:30.543198','ENSIASD_joueur',NULL,NULL),(274,_binary '',0,0,'2026-12-26 09:29:53.872497',0,'akouhanimane12@gmail.com','2026-12-27 15:11:30.983182',1,_binary '\0',0,'65536:13c5dc1712ee70863675ab997d707821:6636543e5691574d13b1d08b4e2c248a041984b714ea663bba9990ce46365892','LOCAL',NULL,'USER',0,0,'2026-12-27 15:11:30.987193','imane',NULL,NULL);
/*!40000 ALTER TABLE `users` ENABLE KEYS */;
UNLOCK TABLES;
SET @@SESSION.SQL_LOG_BIN = @MYSQLDUMP_TEMP_LOG_BIN;
/*!40103 SET TIME_ZONE=@OLD_TIME_ZONE */;

/*!40101 SET SQL_MODE=@OLD_SQL_MODE */;
/*!40014 SET FOREIGN_KEY_CHECKS=@OLD_FOREIGN_KEY_CHECKS */;
/*!40014 SET UNIQUE_CHECKS=@OLD_UNIQUE_CHECKS */;
/*!40101 SET CHARACTER_SET_CLIENT=@OLD_CHARACTER_SET_CLIENT */;
/*!40101 SET CHARACTER_SET_RESULTS=@OLD_CHARACTER_SET_RESULTS */;
/*!40101 SET COLLATION_CONNECTION=@OLD_COLLATION_CONNECTION */;
/*!40111 SET SQL_NOTES=@OLD_SQL_NOTES */;

-- Dump completed on 2026-12-27 15:15:56
