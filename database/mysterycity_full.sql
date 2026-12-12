-- MySQL dump 10.13  Distrib 26.10.0, for Win64 (x86_64)
--
-- Host: localhost    Database: mysterycity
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

SET @@GLOBAL.GTID_PURGED=/*!80000 '+'*/ 'd4010b86-e424-11f1-a76b-0068eb921589:1-33';

--
-- Current Database: `mysterycity`
--

CREATE DATABASE /*!32312 IF NOT EXISTS*/ `mysterycity` /*!40100 DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci */ /*!80016 DEFAULT ENCRYPTION='N' */;

USE `mysterycity`;

--
-- Table structure for table `achievements`
--

DROP TABLE IF EXISTS `achievements`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `achievements` (
  `id_achievement` bigint NOT NULL AUTO_INCREMENT,
  `code` varchar(50) COLLATE utf8mb4_unicode_ci NOT NULL,
  `title` varchar(100) COLLATE utf8mb4_unicode_ci NOT NULL,
  `description` text COLLATE utf8mb4_unicode_ci,
  `icon_name` varchar(50) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `xp_reward` int NOT NULL DEFAULT '0',
  PRIMARY KEY (`id_achievement`),
  UNIQUE KEY `code` (`code`),
  CONSTRAINT `chk_achievements_xp` CHECK ((`xp_reward` >= 0))
) ENGINE=InnoDB AUTO_INCREMENT=52 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `achievements`
--

LOCK TABLES `achievements` WRITE;
/*!40000 ALTER TABLE `achievements` DISABLE KEYS */;
INSERT INTO `achievements` VALUES (1,'FIRST_QUIZ','Premier Quiz','Completez votre premier quiz avec succes','star',10),(2,'PERFECT_SCORE','Score Parfait','Obtenez 100/100 sur n importe quel defi','trophy',25),(3,'SPEED_DEMON','Vitesse Eclair','Completez un defi en moins de 30 secondes','lightning',15),(4,'EXPLORER','Explorateur','Completez tous les defis disponibles','compass',50),(5,'MASTER','Maitre de la Ville','Atteignez le niveau 5','crown',100);
/*!40000 ALTER TABLE `achievements` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `admin_logs`
--

DROP TABLE IF EXISTS `admin_logs`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `admin_logs` (
  `id_log` bigint NOT NULL AUTO_INCREMENT,
  `id_user` bigint NOT NULL,
  `action_type` varchar(50) COLLATE utf8mb4_unicode_ci NOT NULL,
  `target_type` varchar(50) COLLATE utf8mb4_unicode_ci NOT NULL,
  `target_id` bigint DEFAULT NULL,
  `description` text COLLATE utf8mb4_unicode_ci,
  `ip_address` varchar(45) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id_log`),
  KEY `idx_admin_logs_user` (`id_user`,`created_at` DESC),
  KEY `idx_admin_logs_type` (`action_type`,`created_at` DESC),
  CONSTRAINT `fk_admin_logs_user` FOREIGN KEY (`id_user`) REFERENCES `users` (`id_user`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `admin_logs`
--

LOCK TABLES `admin_logs` WRITE;
/*!40000 ALTER TABLE `admin_logs` DISABLE KEYS */;
/*!40000 ALTER TABLE `admin_logs` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `attempt_answers`
--

DROP TABLE IF EXISTS `attempt_answers`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `attempt_answers` (
  `id_answer` bigint NOT NULL AUTO_INCREMENT,
  `id_attempt` bigint NOT NULL,
  `id_question` bigint NOT NULL,
  `selected_option` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `is_correct` tinyint(1) NOT NULL DEFAULT '0',
  PRIMARY KEY (`id_answer`),
  KEY `fk_answers_attempt` (`id_attempt`),
  KEY `fk_answers_question` (`id_question`),
  CONSTRAINT `fk_answers_attempt` FOREIGN KEY (`id_attempt`) REFERENCES `attempts` (`id_attempt`) ON DELETE CASCADE,
  CONSTRAINT `fk_answers_question` FOREIGN KEY (`id_question`) REFERENCES `questions` (`id_question`) ON DELETE CASCADE
) ENGINE=InnoDB AUTO_INCREMENT=52 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `attempt_answers`
--

LOCK TABLES `attempt_answers` WRITE;
/*!40000 ALTER TABLE `attempt_answers` DISABLE KEYS */;
INSERT INTO `attempt_answers` VALUES (1,1,1,'A',0),(2,1,2,'B',1),(3,1,3,'A',0),(4,1,4,'A',0),(5,1,5,'D',0),(6,2,1,'C',1),(7,2,2,'B',1),(8,2,3,'B',1),(9,2,4,'D',0),(10,2,5,'A',1);
/*!40000 ALTER TABLE `attempt_answers` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `attempts`
--

DROP TABLE IF EXISTS `attempts`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `attempts` (
  `id_attempt` bigint NOT NULL AUTO_INCREMENT,
  `id_user` bigint NOT NULL,
  `id_challenge` bigint NOT NULL,
  `score` int NOT NULL,
  `success` tinyint(1) NOT NULL DEFAULT '0',
  `xp_earned` int NOT NULL DEFAULT '0',
  `completed_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id_attempt`),
  KEY `fk_attempts_challenge` (`id_challenge`),
  KEY `idx_attempts_user` (`id_user`,`completed_at` DESC),
  CONSTRAINT `fk_attempts_challenge` FOREIGN KEY (`id_challenge`) REFERENCES `challenges` (`id_challenge`) ON DELETE RESTRICT,
  CONSTRAINT `fk_attempts_user` FOREIGN KEY (`id_user`) REFERENCES `users` (`id_user`) ON DELETE CASCADE,
  CONSTRAINT `chk_attempts_score` CHECK ((`score` between 0 and 100))
) ENGINE=InnoDB AUTO_INCREMENT=52 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `attempts`
--

LOCK TABLES `attempts` WRITE;
/*!40000 ALTER TABLE `attempts` DISABLE KEYS */;
INSERT INTO `attempts` VALUES (1,2,1,20,0,0,'2026-11-19 20:17:03'),(2,52,1,80,1,50,'2026-11-19 20:22:31'),(3,52,2,75,1,70,'2026-11-19 20:23:20'),(4,52,3,89,1,100,'2026-11-19 20:24:02'),(5,52,4,65,1,120,'2026-11-19 20:24:39');
/*!40000 ALTER TABLE `attempts` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `challenges`
--

DROP TABLE IF EXISTS `challenges`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `challenges` (
  `id_challenge` bigint NOT NULL AUTO_INCREMENT,
  `title` varchar(100) COLLATE utf8mb4_unicode_ci NOT NULL,
  `description` text COLLATE utf8mb4_unicode_ci,
  `type` varchar(10) COLLATE utf8mb4_unicode_ci NOT NULL,
  `difficulty` varchar(20) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'FACILE',
  `order_index` int NOT NULL,
  `xp_reward` int NOT NULL DEFAULT '0',
  `is_active` tinyint(1) NOT NULL DEFAULT '1',
  PRIMARY KEY (`id_challenge`),
  UNIQUE KEY `uk_challenges_order` (`order_index`),
  CONSTRAINT `chk_challenges_difficulty` CHECK ((`difficulty` in (_utf8mb4'FACILE',_utf8mb4'MOYENNE',_utf8mb4'DIFFICILE'))),
  CONSTRAINT `chk_challenges_type` CHECK ((`type` in (_utf8mb4'QUIZ',_utf8mb4'MEMORY',_utf8mb4'LOGIC',_utf8mb4'ARENA')))
) ENGINE=InnoDB AUTO_INCREMENT=52 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `challenges`
--

LOCK TABLES `challenges` WRITE;
/*!40000 ALTER TABLE `challenges` DISABLE KEYS */;
INSERT INTO `challenges` VALUES (1,'La Bibliothèque','Une vieille bibliothèque aux étagères immenses. Pour passer, prouvez vos connaissances avec un quiz de 5 questions.','QUIZ','FACILE',1,50,1),(2,'La Forêt mystérieuse','Sous les arbres centenaires se cachent des symboles. Retrouvez les 6 paires avant que la nuit ne tombe.','MEMORY','MOYENNE',2,70,1),(3,'Le Laboratoire secret','Un laboratoire d\'alchimie baigné de lumière dorée. Retrouvez les 6 artefacts cachés pour percer le secret de l\'atelier.','LOGIC','MOYENNE',3,100,1),(4,'L\'Arène chronométrée','Un colisée céleste où vos réflexes sont mis à l\'épreuve : touchez les boucliers dorés et cristaux en 30 secondes tout en évitant les pièges !','ARENA','DIFFICILE',4,120,1);
/*!40000 ALTER TABLE `challenges` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `notifications`
--

DROP TABLE IF EXISTS `notifications`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `notifications` (
  `id_notification` bigint NOT NULL AUTO_INCREMENT,
  `id_user` bigint NOT NULL,
  `type` varchar(50) COLLATE utf8mb4_unicode_ci NOT NULL,
  `title` varchar(200) COLLATE utf8mb4_unicode_ci NOT NULL,
  `message` text COLLATE utf8mb4_unicode_ci NOT NULL,
  `link` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `is_read` tinyint(1) NOT NULL DEFAULT '0',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id_notification`),
  KEY `idx_notifications_unread` (`id_user`,`is_read`,`created_at` DESC),
  CONSTRAINT `fk_notifications_user` FOREIGN KEY (`id_user`) REFERENCES `users` (`id_user`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `notifications`
--

LOCK TABLES `notifications` WRITE;
/*!40000 ALTER TABLE `notifications` DISABLE KEYS */;
/*!40000 ALTER TABLE `notifications` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `progression`
--

DROP TABLE IF EXISTS `progression`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `progression` (
  `id_user` bigint NOT NULL,
  `id_challenge` bigint NOT NULL,
  `status` varchar(12) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'LOCKED',
  `best_score` int NOT NULL DEFAULT '0',
  `reward_given` tinyint(1) NOT NULL DEFAULT '0',
  PRIMARY KEY (`id_user`,`id_challenge`),
  KEY `fk_progression_challenge` (`id_challenge`),
  CONSTRAINT `fk_progression_challenge` FOREIGN KEY (`id_challenge`) REFERENCES `challenges` (`id_challenge`) ON DELETE CASCADE,
  CONSTRAINT `fk_progression_user` FOREIGN KEY (`id_user`) REFERENCES `users` (`id_user`) ON DELETE CASCADE,
  CONSTRAINT `chk_progression_status` CHECK ((`status` in (_utf8mb4'LOCKED',_utf8mb4'AVAILABLE',_utf8mb4'COMPLETED')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `progression`
--

LOCK TABLES `progression` WRITE;
/*!40000 ALTER TABLE `progression` DISABLE KEYS */;
INSERT INTO `progression` VALUES (2,1,'COMPLETED',100,1),(2,2,'COMPLETED',90,1),(2,3,'COMPLETED',80,1),(2,4,'AVAILABLE',0,0),(3,1,'COMPLETED',80,1),(3,2,'COMPLETED',70,1),(3,3,'AVAILABLE',0,0),(3,4,'LOCKED',0,0),(4,1,'COMPLETED',60,1),(4,2,'AVAILABLE',0,0),(4,3,'LOCKED',0,0),(4,4,'LOCKED',0,0),(52,1,'COMPLETED',80,1),(52,2,'COMPLETED',75,1),(52,3,'COMPLETED',89,1),(52,4,'COMPLETED',65,1);
/*!40000 ALTER TABLE `progression` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `questions`
--

DROP TABLE IF EXISTS `questions`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `questions` (
  `id_question` bigint NOT NULL AUTO_INCREMENT,
  `id_challenge` bigint NOT NULL,
  `question_text` text COLLATE utf8mb4_unicode_ci NOT NULL,
  `option_a` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `option_b` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `option_c` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `option_d` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `correct_option` varchar(255) COLLATE utf8mb4_unicode_ci NOT NULL,
  `widget_type` varchar(10) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'TEXT',
  `points` int NOT NULL DEFAULT '20',
  PRIMARY KEY (`id_question`),
  KEY `fk_questions_challenge` (`id_challenge`),
  CONSTRAINT `fk_questions_challenge` FOREIGN KEY (`id_challenge`) REFERENCES `challenges` (`id_challenge`) ON DELETE CASCADE,
  CONSTRAINT `chk_questions_points` CHECK ((`points` between 0 and 100)),
  CONSTRAINT `chk_questions_widget` CHECK ((`widget_type` in (_utf8mb4'RADIO',_utf8mb4'NUMPAD',_utf8mb4'YESNO',_utf8mb4'SEQUENCE',_utf8mb4'TEXT')))
) ENGINE=InnoDB AUTO_INCREMENT=52 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `questions`
--

LOCK TABLES `questions` WRITE;
/*!40000 ALTER TABLE `questions` DISABLE KEYS */;
INSERT INTO `questions` VALUES (1,1,'Quel langage est principalement utilisé côté serveur dans Jakarta EE ?','JavaScript','PHP','Java','Python','C','RADIO',20),(2,1,'Quelle annotation déclare une Servlet en Jakarta EE ?','@Servlet','@WebServlet','@Controller','@Route','B','RADIO',20),(3,1,'Quel composant gère le cycle de vie des beans CDI ?','Tomcat','Le conteneur CDI (Weld)','MySQL','Le navigateur','B','RADIO',20),(4,1,'Quelle API Jakarta sert à exposer des services REST ?','JPA','JMS','JAX-RS','WebSocket','C','RADIO',20),(5,1,'Quel objet transporte les données du contrôleur vers la JSP ?','HttpServletRequest','HttpServletResponse','ServletContext','Filter','A','RADIO',20),(6,3,'Quelle est la valeur suivante de la suite : 2, 4, 8, 16, ?',NULL,NULL,NULL,NULL,'32','NUMPAD',20),(7,3,'Complétez la suite : 3, 6, 9, 12, ?',NULL,NULL,NULL,NULL,'15','NUMPAD',20),(8,3,'Tous les gardiens portent une clé. Lina est gardienne. Porte-t-elle une clé ?',NULL,NULL,NULL,NULL,'oui','YESNO',20),(9,3,'Si 5 chats attrapent 5 souris en 5 minutes, combien faut-il de chats pour 100 souris en 100 minutes ?',NULL,NULL,NULL,NULL,'5','NUMPAD',20),(10,3,'Trouvez le nombre manquant : 1, 1, 2, 3, 5, 8, ?',NULL,NULL,NULL,NULL,'13','NUMPAD',20);
/*!40000 ALTER TABLE `questions` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `user_achievements`
--

DROP TABLE IF EXISTS `user_achievements`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `user_achievements` (
  `id_user_achievement` bigint NOT NULL AUTO_INCREMENT,
  `id_user` bigint NOT NULL,
  `id_achievement` bigint NOT NULL,
  `unlocked_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id_user_achievement`),
  UNIQUE KEY `uk_user_achievement` (`id_user`,`id_achievement`),
  KEY `fk_user_achievements_achievement` (`id_achievement`),
  KEY `idx_user_achievements_user` (`id_user`,`unlocked_at` DESC),
  CONSTRAINT `fk_user_achievements_achievement` FOREIGN KEY (`id_achievement`) REFERENCES `achievements` (`id_achievement`) ON DELETE CASCADE,
  CONSTRAINT `fk_user_achievements_user` FOREIGN KEY (`id_user`) REFERENCES `users` (`id_user`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `user_achievements`
--

LOCK TABLES `user_achievements` WRITE;
/*!40000 ALTER TABLE `user_achievements` DISABLE KEYS */;
/*!40000 ALTER TABLE `user_achievements` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `user_sessions`
--

DROP TABLE IF EXISTS `user_sessions`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `user_sessions` (
  `id_session` bigint NOT NULL AUTO_INCREMENT,
  `id_user` bigint NOT NULL,
  `session_id` varchar(255) COLLATE utf8mb4_unicode_ci NOT NULL,
  `ip_address` varchar(45) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `user_agent` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `login_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `logout_at` datetime DEFAULT NULL,
  PRIMARY KEY (`id_session`),
  KEY `idx_user_sessions_user` (`id_user`,`login_at` DESC),
  CONSTRAINT `fk_user_sessions_user` FOREIGN KEY (`id_user`) REFERENCES `users` (`id_user`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `user_sessions`
--

LOCK TABLES `user_sessions` WRITE;
/*!40000 ALTER TABLE `user_sessions` DISABLE KEYS */;
/*!40000 ALTER TABLE `user_sessions` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `users`
--

DROP TABLE IF EXISTS `users`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `users` (
  `id_user` bigint NOT NULL AUTO_INCREMENT,
  `username` varchar(50) COLLATE utf8mb4_unicode_ci NOT NULL,
  `email` varchar(120) COLLATE utf8mb4_unicode_ci NOT NULL,
  `password_hash` varchar(255) COLLATE utf8mb4_unicode_ci NOT NULL,
  `role` varchar(10) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'PLAYER',
  `total_xp` int NOT NULL DEFAULT '0',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id_user`),
  UNIQUE KEY `uk_users_email` (`email`),
  CONSTRAINT `chk_users_role` CHECK ((`role` in (_utf8mb4'PLAYER',_utf8mb4'ADMIN')))
) ENGINE=InnoDB AUTO_INCREMENT=103 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `users`
--

LOCK TABLES `users` WRITE;
/*!40000 ALTER TABLE `users` DISABLE KEYS */;
INSERT INTO `users` VALUES (1,'admin','admin@mysterycity.local','65536:5bd055b8c2d2898cd45b0e49ba99e1a3:64edf5b39779e3aec7d5db45db1ce966c323f8f75d87a3678188b7bba5027fb6','ADMIN',0,'2026-11-19 14:27:32'),(2,'ali','ali@mysterycity.local','65536:bdd1c0e541726dbb5f593442d3cbd8de:24b5c0b7f9f1c4902ffc76f77746cd55c40473bd60c4f433dbbd1895371b6b3b','PLAYER',220,'2026-11-19 14:27:32'),(3,'sara','sara@mysterycity.local','65536:bdd1c0e541726dbb5f593442d3cbd8de:24b5c0b7f9f1c4902ffc76f77746cd55c40473bd60c4f433dbbd1895371b6b3b','PLAYER',120,'2026-11-19 14:27:32'),(4,'yassine','yassine@mysterycity.local','65536:bdd1c0e541726dbb5f593442d3cbd8de:24b5c0b7f9f1c4902ffc76f77746cd55c40473bd60c4f433dbbd1895371b6b3b','PLAYER',50,'2026-11-19 14:27:32'),(52,'bouchra','imaneakouhan34@gmail.com','65536:7ae5a06634fe9ee359f711014d083c27:ae09b70d1a2225d43ae5e9aeb99cffa9302c24c63abf51d18019ababf928a094','PLAYER',340,'2026-11-19 20:20:05');
/*!40000 ALTER TABLE `users` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Dumping routines for database 'mysterycity'
--
SET @@SESSION.SQL_LOG_BIN = @MYSQLDUMP_TEMP_LOG_BIN;
/*!40103 SET TIME_ZONE=@OLD_TIME_ZONE */;

/*!40101 SET SQL_MODE=@OLD_SQL_MODE */;
/*!40014 SET FOREIGN_KEY_CHECKS=@OLD_FOREIGN_KEY_CHECKS */;
/*!40014 SET UNIQUE_CHECKS=@OLD_UNIQUE_CHECKS */;
/*!40101 SET CHARACTER_SET_CLIENT=@OLD_CHARACTER_SET_CLIENT */;
/*!40101 SET CHARACTER_SET_RESULTS=@OLD_CHARACTER_SET_RESULTS */;
/*!40101 SET COLLATION_CONNECTION=@OLD_COLLATION_CONNECTION */;
/*!40111 SET SQL_NOTES=@OLD_SQL_NOTES */;

-- Dump completed on 2026-11-20  1:29:41
