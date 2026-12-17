-- phpMyAdmin SQL Dump
-- version 5.2.1
-- https://www.phpmyadmin.net/
--
-- Host: 127.0.0.1
-- Server version: 10.4.32-MariaDB
-- PHP Version: 8.2.12

SET SQL_MODE = "NO_AUTO_VALUE_ON_ZERO";
START TRANSACTION;
SET time_zone = "+00:00";


/*!40101 SET @OLD_CHARACTER_SET_CLIENT=@@CHARACTER_SET_CLIENT */;
/*!40101 SET @OLD_CHARACTER_SET_RESULTS=@@CHARACTER_SET_RESULTS */;
/*!40101 SET @OLD_COLLATION_CONNECTION=@@COLLATION_CONNECTION */;
/*!40101 SET NAMES utf8mb4 */;

--
-- Database: `navicampus_db`
--

-- --------------------------------------------------------

--
-- Table structure for table `block_entrances`
--

CREATE TABLE `block_entrances` (
  `entrance_id` varchar(32) NOT NULL,
  `block_name` varchar(100) NOT NULL,
  `entrance_label` varchar(100) NOT NULL,
  `latitude` double NOT NULL,
  `longitude` double NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

--
-- Dumping data for table `block_entrances`
--

INSERT INTO `block_entrances` (`entrance_id`, `block_name`, `entrance_label`, `latitude`, `longitude`) VALUES
('ent_01', 'A Block', 'A Block Entrance', 51.495747, -3.211929),
('ent_02', 'P Block', 'P Block Entrance', 51.495297, -3.212524),
('ent_03', 'O Block', 'O Block Entrance', 51.496385, -3.214108);

-- --------------------------------------------------------

--
-- Table structure for table `rooms`
--

CREATE TABLE `rooms` (
  `id` int(11) NOT NULL,
  `room_code` varchar(50) NOT NULL,
  `room_name` varchar(100) NOT NULL,
  `block_name` varchar(100) NOT NULL,
  `floor` int(11) NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

--
-- Dumping data for table `rooms`
--

INSERT INTO `rooms` (`id`, `room_code`, `room_name`, `block_name`, `floor`) VALUES
(1, 'ent', 'A Block Entrance', 'A Block', 0),
(2, 'A0.09', 'Room A0.09', 'A Block', 0),
(3, 'A0.10', 'Room A0.10', 'A Block', 0),
(4, 'A0.11', 'Room A0.11', 'A Block', 0),
(5, 'A0.21a', 'Room A0.21a', 'A Block', 0),
(6, 'A0.31', 'Room A0.31', 'A Block', 0),
(7, 'nexus', 'Nexus Space', 'A Block', 1),
(8, 'ent', 'O Block Entrance', 'O Block', 0),
(9, 'atrium', 'The Atrium', 'O Block', 0),
(10, 'O1.08', 'Room O1.08', 'O Block', 1),
(11, 'O1.09', 'Room O1.09', 'O Block', 1),
(12, 'O1.10', 'Room O1.10', 'O Block', 1),
(13, 'O1.11', 'Room O1.11', 'O Block', 1),
(14, 'O1.16', 'Room O1.16', 'O Block', 1),
(15, 'ent', 'P Block Entrance', 'P Block', 0),
(16, 'hub', 'The Hub', 'P Block', 0),
(17, 'library', 'Library Services', 'P Block', 0),
(18, 'gym', 'MetActive Gym', 'P Block', 1);

--
-- Indexes for dumped tables
--

--
-- Indexes for table `block_entrances`
--
ALTER TABLE `block_entrances`
  ADD PRIMARY KEY (`entrance_id`);

--
-- Indexes for table `rooms`
--
ALTER TABLE `rooms`
  ADD PRIMARY KEY (`id`);

--
-- AUTO_INCREMENT for dumped tables
--

--
-- AUTO_INCREMENT for table `rooms`
--
ALTER TABLE `rooms`
  MODIFY `id` int(11) NOT NULL AUTO_INCREMENT, AUTO_INCREMENT=19;
COMMIT;

/*!40101 SET CHARACTER_SET_CLIENT=@OLD_CHARACTER_SET_CLIENT */;
/*!40101 SET CHARACTER_SET_RESULTS=@OLD_CHARACTER_SET_RESULTS */;
/*!40101 SET COLLATION_CONNECTION=@OLD_COLLATION_CONNECTION */;
