-- ----------------------------------------------------------------------------
-- MySQL Workbench Migration
-- Migrated Schemata: CRM
-- Source Schemata: CRM
-- Created: Tue Aug 16 12:33:38 2016
-- ----------------------------------------------------------------------------

SET FOREIGN_KEY_CHECKS = 0;;

-- ----------------------------------------------------------------------------
-- Schema CRM
-- ----------------------------------------------------------------------------
DROP SCHEMA IF EXISTS `CRM` ;
CREATE SCHEMA IF NOT EXISTS `CRM` ;

-- ----------------------------------------------------------------------------
-- Table CRM.Assigns
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `CRM`.`Assigns` (
  `ID` INT NOT NULL AUTO_INCREMENT,
  `InteractionID` INT NOT NULL,
  `UserID` INT NOT NULL,
  `isActive` TINYINT(1) NOT NULL,
  `CreatedDate` DATETIME NOT NULL,
  `ModifiedDate` DATETIME NOT NULL,
  `version` BIGINT NULL,
  `userCreated` INT NULL,
  PRIMARY KEY (`ID`),
  CONSTRAINT `FK_fy5fhi75hrjbjaa39d4mh54gl`
    FOREIGN KEY (`InteractionID`)
    REFERENCES `CRM`.`InteractionServices` (`ID`)
    ON DELETE NO ACTION
    ON UPDATE NO ACTION);

-- ----------------------------------------------------------------------------
-- Table CRM.Company
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `CRM`.`Company` (
  `ID` INT NOT NULL AUTO_INCREMENT,
  `NIPT` VARCHAR(250) NULL,
  `Name` VARCHAR(250) NULL,
  `Status` VARCHAR(250) NULL,
  `Representative` VARCHAR(250) NULL,
  `Region` VARCHAR(250) NULL,
  `CreatedDate` DATETIME NULL,
  `ModifiedDate` DATETIME NULL,
  `version` BIGINT NULL,
  `isActive` TINYINT(1) NULL,
  `userCreated` INT NULL,
  PRIMARY KEY (`ID`));

-- ----------------------------------------------------------------------------
-- Table CRM.sysdiagrams
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `CRM`.`sysdiagrams` (
  `name` VARCHAR(160) NOT NULL,
  `principal_id` INT NOT NULL,
  `diagram_id` INT NOT NULL AUTO_INCREMENT,
  `version` INT NULL,
  `definition` LONGBLOB NULL,
  PRIMARY KEY (`diagram_id`),
  UNIQUE INDEX `UK_principal_name` (`principal_id` ASC, `name` ASC));

-- ----------------------------------------------------------------------------
-- Table CRM.UserRights
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `CRM`.`UserRights` (
  `ID` INT NOT NULL AUTO_INCREMENT,
  `Name` VARCHAR(50) NOT NULL,
  `Description` VARCHAR(200) NOT NULL,
  `RoleID` INT NOT NULL,
  `version` BIGINT NULL,
  `createdDate` DATETIME NULL,
  `isActive` TINYINT(1) NULL,
  `modifiedDate` DATETIME NULL,
  `userCreated` INT NULL,
  PRIMARY KEY (`ID`));

-- ----------------------------------------------------------------------------
-- Table CRM.Aims
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `CRM`.`Aims` (
  `ID` INT NOT NULL AUTO_INCREMENT,
  `AimDescription` VARCHAR(50) NOT NULL,
  `isActive` TINYINT(1) NOT NULL,
  `CreatedDate` DATETIME NOT NULL,
  `ModifiedDate` DATETIME NOT NULL,
  `version` BIGINT NULL,
  `userCreated` INT NULL,
  PRIMARY KEY (`ID`));

-- ----------------------------------------------------------------------------
-- Table CRM.BussinessTypes
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `CRM`.`BussinessTypes` (
  `ID` INT NOT NULL AUTO_INCREMENT,
  `BussinessType` VARCHAR(50) NOT NULL,
  `isActive` TINYINT(1) NOT NULL,
  `CreatedDate` DATETIME NOT NULL,
  `ModifiedDate` DATETIME NOT NULL,
  `version` BIGINT NULL,
  `userCreated` INT NULL,
  PRIMARY KEY (`ID`));

-- ----------------------------------------------------------------------------
-- Table CRM.Cities
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `CRM`.`Cities` (
  `ID` INT NOT NULL AUTO_INCREMENT,
  `Description` VARCHAR(200) NOT NULL,
  `StateID` INT NOT NULL,
  `isActive` TINYINT(1) NOT NULL,
  `CreatedDate` DATETIME NOT NULL,
  `ModifiedDate` DATETIME NOT NULL,
  `version` BIGINT NULL,
  `userCreated` INT NULL,
  PRIMARY KEY (`ID`),
  CONSTRAINT `FK_o2CRMCities_o2CRMStates`
    FOREIGN KEY (`StateID`)
    REFERENCES `CRM`.`States` (`ID`)
    ON DELETE NO ACTION
    ON UPDATE NO ACTION);

-- ----------------------------------------------------------------------------
-- Table CRM.Claims
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `CRM`.`Claims` (
  `ID` INT NOT NULL AUTO_INCREMENT,
  `ClaimDescription` VARCHAR(50) NOT NULL,
  `isActive` TINYINT(1) NOT NULL,
  `ModifiedDate` DATETIME NOT NULL,
  `CreatedDate` DATETIME NOT NULL,
  `version` BIGINT NULL,
  `userCreated` INT NULL,
  PRIMARY KEY (`ID`));

-- ----------------------------------------------------------------------------
-- Table CRM.Clients
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `CRM`.`Clients` (
  `ID` INT NOT NULL,
  `ClientName` VARCHAR(50) NOT NULL,
  `LegalStatus` VARCHAR(50) NOT NULL,
  `BussinessType` INT NOT NULL,
  `Phone` VARCHAR(50) NOT NULL,
  `MobilePhone` VARCHAR(50) NOT NULL,
  `Administrator` VARCHAR(50) NOT NULL,
  `NIPT` VARCHAR(50) NOT NULL,
  `OtherInformation` LONGTEXT NOT NULL,
  `Priority` INT NOT NULL,
  `ClientSinceDate` DATETIME NOT NULL,
  `Fax` VARCHAR(50) NOT NULL,
  `Address` VARCHAR(100) NOT NULL,
  `Email` VARCHAR(70) NOT NULL,
  `Website` VARCHAR(80) NOT NULL,
  `City` INT NOT NULL,
  `NumberOfEmployee` INT NOT NULL,
  `Status` INT NOT NULL,
  `UserIDAssistent` INT NOT NULL,
  `UserModified` INT NOT NULL,
  `UserCreated` INT NOT NULL,
  `isActive` TINYINT(1) NOT NULL,
  `CreatedDate` DATETIME NOT NULL,
  `ModifiedDate` DATETIME NOT NULL,
  `version` BIGINT NULL,
  PRIMARY KEY (`ID`),
  CONSTRAINT `FK_o2CRMClients_o2CRMBussinessTypes`
    FOREIGN KEY (`BussinessType`)
    REFERENCES `CRM`.`BussinessTypes` (`ID`)
    ON DELETE NO ACTION
    ON UPDATE NO ACTION,
  CONSTRAINT `FK_o2CRMClients_o2CRMPriorities`
    FOREIGN KEY (`Priority`)
    REFERENCES `CRM`.`Priorities` (`ID`)
    ON DELETE NO ACTION
    ON UPDATE NO ACTION);

-- ----------------------------------------------------------------------------
-- Table CRM.ContactClients
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `CRM`.`ContactClients` (
  `ClientID` INT NOT NULL,
  `ID` INT NOT NULL AUTO_INCREMENT,
  `Name` VARCHAR(50) NOT NULL,
  `Surname` VARCHAR(50) NOT NULL,
  `Position` VARCHAR(50) NOT NULL,
  `Departament` VARCHAR(50) NOT NULL,
  `Email` VARCHAR(100) NOT NULL,
  `OfficeAddress` VARCHAR(100) NOT NULL,
  `Information` LONGTEXT NOT NULL,
  `OfficeNumber` VARCHAR(100) NOT NULL,
  `MobilePhone` VARCHAR(100) NOT NULL,
  `Fax` VARCHAR(100) NOT NULL,
  `UserModified` INT NULL,
  `UserCreated` INT NULL,
  `isActive` TINYINT(1) NOT NULL,
  `CreatedDate` DATETIME NOT NULL,
  `ModifiedDate` DATETIME NOT NULL,
  `version` BIGINT NULL,
  PRIMARY KEY (`ID`),
  CONSTRAINT `FK_o2CRMContactClients_o2CRMClients`
    FOREIGN KEY (`ClientID`)
    REFERENCES `CRM`.`Clients` (`ID`)
    ON DELETE NO ACTION
    ON UPDATE NO ACTION);

-- ----------------------------------------------------------------------------
-- Table CRM.Contracts
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `CRM`.`Contracts` (
  `ID` INT NOT NULL AUTO_INCREMENT,
  `ClientID` INT NOT NULL,
  `Type` INT NOT NULL,
  `DateStarted` DATETIME NOT NULL,
  `DateFinished` DATETIME NOT NULL,
  `Status` INT NOT NULL,
  `ContractValue` DECIMAL(19,4) NOT NULL,
  `Currency` INT NOT NULL,
  `ExchangeRate` DOUBLE NOT NULL,
  `Information` LONGTEXT NOT NULL,
  `ContractDate` DATETIME NOT NULL,
  `ClientSign` INT NOT NULL,
  `CompanySign` INT NOT NULL,
  `UserModified` INT NOT NULL,
  `UserCreated` INT NOT NULL,
  `isActive` TINYINT(1) NOT NULL,
  `CreatedDate` DATETIME NOT NULL,
  `ModifiedDate` DATETIME NOT NULL,
  `version` BIGINT NULL,
  PRIMARY KEY (`ID`),
  CONSTRAINT `FK_Contracts_Currency`
    FOREIGN KEY (`Currency`)
    REFERENCES `CRM`.`Currency` (`ID`)
    ON DELETE NO ACTION
    ON UPDATE NO ACTION,
  CONSTRAINT `FK_o2CRMContracts_o2CRMContractTypes`
    FOREIGN KEY (`Type`)
    REFERENCES `CRM`.`ContractTypes` (`ID`)
    ON DELETE NO ACTION
    ON UPDATE NO ACTION);

-- ----------------------------------------------------------------------------
-- Table CRM.ContractTypes
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `CRM`.`ContractTypes` (
  `ID` INT NOT NULL AUTO_INCREMENT,
  `Description` VARCHAR(50) NOT NULL,
  `isActive` TINYINT(1) NOT NULL,
  `CreatedDate` DATETIME NOT NULL,
  `ModifiedDate` DATETIME NOT NULL,
  `version` BIGINT NULL,
  `userCreated` INT NULL,
  PRIMARY KEY (`ID`));

-- ----------------------------------------------------------------------------
-- Table CRM.Email
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `CRM`.`Email` (
  `ID` INT NOT NULL AUTO_INCREMENT,
  `Email` VARCHAR(200) NOT NULL,
  `Password` VARCHAR(200) NOT NULL,
  `isActive` TINYINT(1) NOT NULL,
  `CreatedDate` DATETIME NOT NULL,
  `ModifiedDate` DATETIME NOT NULL,
  `version` BIGINT NULL,
  `userCreated` INT NULL,
  PRIMARY KEY (`ID`));

-- ----------------------------------------------------------------------------
-- Table CRM.EventCategories
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `CRM`.`EventCategories` (
  `ID` INT NOT NULL AUTO_INCREMENT,
  `Description` VARCHAR(50) NOT NULL,
  `isActive` TINYINT(1) NOT NULL,
  `CreatedDate` DATETIME NOT NULL,
  `ModifiedDate` DATETIME NOT NULL,
  `version` BIGINT NULL,
  `userCreated` INT NULL,
  PRIMARY KEY (`ID`));

-- ----------------------------------------------------------------------------
-- Table CRM.Events
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `CRM`.`Events` (
  `ID` INT NOT NULL AUTO_INCREMENT,
  `ContactID` INT NOT NULL,
  `ContactWay` VARCHAR(50) NOT NULL,
  `ContactDate` DATETIME NOT NULL,
  `Category` INT NOT NULL,
  `UserCreated` INT NOT NULL,
  `Information` VARCHAR(1000) NOT NULL,
  `ReContact` TINYINT(1) NOT NULL,
  `ReContactDate` DATETIME NOT NULL,
  `ReContactWay` INT NOT NULL,
  `isActive` TINYINT(1) NOT NULL,
  `CreatedDate` DATETIME NOT NULL,
  `ModifiedDate` DATETIME NOT NULL,
  `version` BIGINT NULL,
  PRIMARY KEY (`ID`),
  CONSTRAINT `FK_o2CRMEvents_o2CRMEventCategories`
    FOREIGN KEY (`Category`)
    REFERENCES `CRM`.`EventCategories` (`ID`)
    ON DELETE NO ACTION
    ON UPDATE NO ACTION);

-- ----------------------------------------------------------------------------
-- Table CRM.InteractionCategories
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `CRM`.`InteractionCategories` (
  `ID` INT NOT NULL AUTO_INCREMENT,
  `Description` VARCHAR(50) NOT NULL,
  `isActive` TINYINT(1) NOT NULL,
  `CreatedDate` DATETIME NOT NULL,
  `ModifiedDate` DATETIME NOT NULL,
  `version` BIGINT NULL,
  `userCreated` INT NULL,
  PRIMARY KEY (`ID`));

-- ----------------------------------------------------------------------------
-- Table CRM.InteractionServiceTypes
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `CRM`.`InteractionServiceTypes` (
  `ID` INT NOT NULL AUTO_INCREMENT,
  `Description` VARCHAR(50) NOT NULL,
  `isActive` TINYINT(1) NOT NULL,
  `CreatedDate` DATETIME NOT NULL,
  `ModifiedDate` DATETIME NOT NULL,
  `version` BIGINT NULL,
  `userCreated` INT NULL,
  PRIMARY KEY (`ID`));

-- ----------------------------------------------------------------------------
-- Table CRM.InteractionServices
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `CRM`.`InteractionServices` (
  `ID` INT NOT NULL AUTO_INCREMENT,
  `ClientContactID` INT NOT NULL,
  `UserModified` INT NOT NULL,
  `Place` INT NOT NULL,
  `DateStarted` DATETIME NOT NULL,
  `DateFinished` DATETIME NOT NULL,
  `AimID` INT NOT NULL,
  `UserDescription` LONGTEXT NOT NULL,
  `Status` INT NOT NULL,
  `Priority` INT NOT NULL,
  `Contract` TINYINT(1) NOT NULL,
  `Price` DOUBLE NOT NULL,
  `OtherCost` DOUBLE NOT NULL,
  `Currency` INT NOT NULL,
  `ExchangeRate` DOUBLE NOT NULL,
  `Period` DOUBLE NOT NULL,
  `UserCreated` INT NOT NULL,
  `CategoryID` INT NOT NULL,
  `isActive` TINYINT(1) NOT NULL,
  `CreatedDate` DATETIME NOT NULL,
  `ModifiedDate` DATETIME NOT NULL,
  `version` BIGINT NULL,
  PRIMARY KEY (`ID`),
  CONSTRAINT `FK_InteractionServices_Aims`
    FOREIGN KEY (`AimID`)
    REFERENCES `CRM`.`Aims` (`ID`)
    ON DELETE NO ACTION
    ON UPDATE NO ACTION,
  CONSTRAINT `FK_InteractionServices_ContactClients`
    FOREIGN KEY (`ClientContactID`)
    REFERENCES `CRM`.`ContactClients` (`ID`)
    ON DELETE NO ACTION
    ON UPDATE NO ACTION,
  CONSTRAINT `FK_InteractionServices_InteractionCategories`
    FOREIGN KEY (`CategoryID`)
    REFERENCES `CRM`.`InteractionCategories` (`ID`)
    ON DELETE NO ACTION
    ON UPDATE NO ACTION);

-- ----------------------------------------------------------------------------
-- Table CRM.InteractionLogs
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `CRM`.`InteractionLogs` (
  `ID` INT NOT NULL AUTO_INCREMENT,
  `InteractionID` INT NOT NULL,
  `UserID` INT NOT NULL,
  `Note` LONGTEXT NOT NULL,
  `InteractionStatus` INT NOT NULL,
  `TimePeriod` DOUBLE NOT NULL,
  `InteractionType` INT NOT NULL,
  `ContactID` INT NOT NULL,
  `Type` INT NOT NULL,
  `CreatedDate` DATETIME NOT NULL,
  `ModifiedDate` DATETIME NOT NULL,
  `version` BIGINT NULL,
  `isActive` TINYINT(1) NULL,
  `userCreated` INT NULL,
  PRIMARY KEY (`ID`),
  CONSTRAINT `FK_3w06dmbbw26hcfgnf5u624ccr`
    FOREIGN KEY (`Type`)
    REFERENCES `CRM`.`InteractionServiceTypes` (`ID`)
    ON DELETE NO ACTION
    ON UPDATE NO ACTION,
  CONSTRAINT `FK_Logs_InteractionServices`
    FOREIGN KEY (`InteractionID`)
    REFERENCES `CRM`.`InteractionServices` (`ID`)
    ON DELETE NO ACTION
    ON UPDATE NO ACTION,
  CONSTRAINT `FK_Logs_InteractionServiceTypes`
    FOREIGN KEY (`InteractionType`)
    REFERENCES `CRM`.`InteractionServiceTypes` (`ID`)
    ON DELETE NO ACTION
    ON UPDATE NO ACTION);

-- ----------------------------------------------------------------------------
-- Table CRM.PotentialClients
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `CRM`.`PotentialClients` (
  `ID` INT NOT NULL AUTO_INCREMENT,
  `Name` VARCHAR(50) NOT NULL,
  `Phone` VARCHAR(50) NOT NULL,
  `MobilePhone` VARCHAR(50) NOT NULL,
  `Priority` INT NOT NULL,
  `Address` VARCHAR(100) NOT NULL,
  `Email` VARCHAR(70) NOT NULL,
  `Information` VARCHAR(1000) NOT NULL,
  `Status` INT NOT NULL,
  `isActive` TINYINT(1) NOT NULL,
  `CreatedDate` DATETIME NOT NULL,
  `ModifiedDate` DATETIME NOT NULL,
  `version` BIGINT NULL,
  `UserCreated` INT NULL,
  PRIMARY KEY (`ID`));

-- ----------------------------------------------------------------------------
-- Table CRM.PotentialContactCategories
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `CRM`.`PotentialContactCategories` (
  `ID` INT NOT NULL AUTO_INCREMENT,
  `Description` VARCHAR(50) NOT NULL,
  `isActive` TINYINT(1) NOT NULL,
  `CreatedDate` DATETIME NOT NULL,
  `ModifiedDate` DATETIME NOT NULL,
  `version` BIGINT NULL,
  `userCreated` INT NULL,
  PRIMARY KEY (`ID`));

-- ----------------------------------------------------------------------------
-- Table CRM.PotentialContacts
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `CRM`.`PotentialContacts` (
  `ID` INT NOT NULL,
  `PotentialClient` INT NOT NULL,
  `Name` VARCHAR(50) NOT NULL,
  `Surname` VARCHAR(50) NOT NULL,
  `Phone` VARCHAR(50) NOT NULL,
  `MobilePhone` VARCHAR(50) NOT NULL,
  `Email` VARCHAR(70) NOT NULL,
  `Priority` INT NOT NULL,
  `Address` VARCHAR(100) NOT NULL,
  `UserAssign` INT NOT NULL,
  `Category` INT NOT NULL,
  `Referenca` INT NOT NULL,
  `UserCreated` INT NOT NULL,
  `Information` LONGTEXT NOT NULL,
  `Status` INT NOT NULL,
  `isActive` TINYINT(1) NOT NULL,
  `CreatedDate` DATETIME NOT NULL,
  `ModifiedDate` DATETIME NOT NULL,
  `version` BIGINT NULL,
  PRIMARY KEY (`ID`),
  CONSTRAINT `FK_o2CRMPotentialContacts_o2CRMPotentialContactCategories`
    FOREIGN KEY (`Category`)
    REFERENCES `CRM`.`PotentialContactCategories` (`ID`)
    ON DELETE NO ACTION
    ON UPDATE NO ACTION,
  CONSTRAINT `FK_o2CRMPotentialContacts_o2CRMPotentialClients`
    FOREIGN KEY (`PotentialClient`)
    REFERENCES `CRM`.`PotentialClients` (`ID`)
    ON DELETE NO ACTION
    ON UPDATE NO ACTION,
  CONSTRAINT `FK_o2CRMPotentialContacts_o2CRMReferences`
    FOREIGN KEY (`Referenca`)
    REFERENCES `CRM`.`Referenca` (`ID`)
    ON DELETE NO ACTION
    ON UPDATE NO ACTION);

-- ----------------------------------------------------------------------------
-- Table CRM.Priorities
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `CRM`.`Priorities` (
  `ID` INT NOT NULL AUTO_INCREMENT,
  `PriorityName` VARCHAR(50) NOT NULL,
  `isActive` TINYINT(1) NOT NULL,
  `CreatedDate` DATETIME NOT NULL,
  `ModifiedDate` DATETIME NOT NULL,
  `version` BIGINT NULL,
  `userCreated` INT NULL,
  PRIMARY KEY (`ID`));

-- ----------------------------------------------------------------------------
-- Table CRM.Referenca
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `CRM`.`Referenca` (
  `ID` INT NOT NULL AUTO_INCREMENT,
  `Description` VARCHAR(50) NOT NULL,
  `isActive` TINYINT(1) NOT NULL,
  `CreatedDate` DATETIME NOT NULL,
  `ModifiedDate` DATETIME NOT NULL,
  `version` BIGINT NULL,
  `userCreated` INT NULL,
  PRIMARY KEY (`ID`));

-- ----------------------------------------------------------------------------
-- Table CRM.Requests
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `CRM`.`Requests` (
  `ID` INT NOT NULL AUTO_INCREMENT,
  `ClientContactID` INT NOT NULL,
  `UserID` INT NOT NULL,
  `ClaimID` INT NOT NULL,
  `Status` INT NOT NULL,
  `Priority` INT NOT NULL,
  `Description` LONGTEXT NOT NULL,
  `isActive` TINYINT(1) NOT NULL,
  `CreatedDate` DATETIME NOT NULL,
  `ModifiedDate` DATETIME NOT NULL,
  `version` BIGINT NULL,
  `userCreated` INT NULL,
  PRIMARY KEY (`ID`),
  CONSTRAINT `FK_o2CRMRequests_o2CRMClaims`
    FOREIGN KEY (`ClaimID`)
    REFERENCES `CRM`.`Claims` (`ID`)
    ON DELETE NO ACTION
    ON UPDATE NO ACTION);

-- ----------------------------------------------------------------------------
-- Table CRM.Roles
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `CRM`.`Roles` (
  `ID` INT NOT NULL AUTO_INCREMENT,
  `NAME` VARCHAR(50) NOT NULL,
  `DESCRIPTION` VARCHAR(300) NULL,
  `isActive` TINYINT(1) NULL,
  `CreatedDate` DATETIME NULL,
  `ModifiedDate` DATETIME NULL,
  `version` BIGINT NULL,
  `userCreated` INT NULL,
  PRIMARY KEY (`ID`));

-- ----------------------------------------------------------------------------
-- Table CRM.States
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `CRM`.`States` (
  `ID` INT NOT NULL AUTO_INCREMENT,
  `Code` VARCHAR(20) NOT NULL,
  `Description` VARCHAR(200) NOT NULL,
  `isActive` TINYINT(1) NOT NULL,
  `CreatedDate` DATETIME NOT NULL,
  `ModifiedDate` DATETIME NOT NULL,
  `version` BIGINT NULL,
  `userCreated` INT NULL,
  PRIMARY KEY (`ID`));

-- ----------------------------------------------------------------------------
-- Table CRM.LOGS
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `CRM`.`LOGS` (
  `ID` INT NOT NULL,
  `log_timestamp` DATETIME NULL,
  `log_level` LONGTEXT NULL,
  `thread_name` LONGTEXT NULL,
  `class_name` LONGTEXT NULL,
  `log_message` LONGTEXT NULL,
  `ex_full` LONGTEXT NULL,
  `ex_short` LONGTEXT NULL,
  `ex_class_name` LONGTEXT NULL,
  `ex_file_name` LONGTEXT NULL,
  `ex_line_number` LONGTEXT NULL,
  `ex_method_name` LONGTEXT NULL,
  `ex_message` LONGTEXT NULL,
  `ex_localized_message` LONGTEXT NULL,
  `user_id` LONGTEXT NULL,
  `username` LONGTEXT NULL,
  `objecttype` LONGTEXT NULL,
  `action` LONGTEXT NULL,
  `appid` LONGTEXT NULL,
  `usersession` LONGTEXT NULL,
  `event` LONGTEXT NULL,
  `objectid` LONGTEXT NULL,
  `moduleid` LONGTEXT NULL,
  `resultid` LONGTEXT NULL);

-- ----------------------------------------------------------------------------
-- Table CRM.Currency
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `CRM`.`Currency` (
  `ID` INT NOT NULL AUTO_INCREMENT,
  `Code` VARCHAR(50) NOT NULL,
  `Description` VARCHAR(200) NOT NULL,
  `UserID` INT NOT NULL,
  `isDefault` INT NOT NULL,
  `CreatedDate` DATETIME NOT NULL,
  `ModifiedDate` DATETIME NOT NULL,
  `Deleted` INT NOT NULL,
  `version` BIGINT NULL,
  `isActive` TINYINT(1) NULL,
  `userCreated` INT NULL,
  PRIMARY KEY (`ID`));

-- ----------------------------------------------------------------------------
-- Table CRM.UserEntityPermission
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `CRM`.`UserEntityPermission` (
  `ID` INT NOT NULL AUTO_INCREMENT,
  `UserRefID` INT NOT NULL,
  `EntityType` INT NOT NULL,
  `EntityID` INT NOT NULL,
  `UserID` INT NOT NULL,
  `CreatedDate` DATETIME NOT NULL,
  `ModifiedDate` DATETIME NOT NULL,
  `Deleted` INT NOT NULL,
  `version` BIGINT NULL,
  `isActive` TINYINT(1) NULL,
  `userCreated` INT NULL,
  PRIMARY KEY (`ID`));

-- ----------------------------------------------------------------------------
-- Table CRM.user_roles
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `CRM`.`user_roles` (
  `UserID` INT NOT NULL,
  `Role` INT NOT NULL,
  CONSTRAINT `FK_h7ny79aoxr4tlyy0jtvtxiiwu`
    FOREIGN KEY (`Role`)
    REFERENCES `CRM`.`Roles` (`ID`)
    ON DELETE NO ACTION
    ON UPDATE NO ACTION);

-- ----------------------------------------------------------------------------
-- Table CRM.UserPermission
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `CRM`.`UserPermission` (
  `ID` INT NOT NULL AUTO_INCREMENT,
  `UserRefID` INT NOT NULL,
  `RightRefID` INT NOT NULL,
  `ReadRight` TINYINT(1) NOT NULL,
  `WriteRight` TINYINT(1) NOT NULL,
  `ExecuteRight` TINYINT(1) NOT NULL,
  `CreatedDate` DATETIME NOT NULL,
  `ModifiedDate` DATETIME NOT NULL,
  `Deleted` INT NOT NULL,
  `version` BIGINT NULL,
  `isActive` TINYINT(1) NULL,
  `userCreated` INT NULL,
  PRIMARY KEY (`ID`));

-- ----------------------------------------------------------------------------
-- Table CRM.Users
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `CRM`.`Users` (
  `ID` INT NOT NULL AUTO_INCREMENT,
  `Name` VARCHAR(50) NOT NULL,
  `Surname` VARCHAR(50) NOT NULL,
  `UserName` VARCHAR(50) NOT NULL,
  `UserPass` VARCHAR(50) NOT NULL,
  `Address` VARCHAR(50) NOT NULL,
  `Phone` VARCHAR(50) NOT NULL,
  `Mobile` VARCHAR(50) NOT NULL,
  `Type` VARCHAR(50) NOT NULL,
  `UserID` INT NOT NULL,
  `CreatedDate` DATETIME NOT NULL,
  `ModifiedDate` DATETIME NOT NULL,
  `Deleted` INT NOT NULL,
  `isActive` TINYINT(1) NOT NULL,
  `theme` VARCHAR(50) NULL,
  `language` VARCHAR(50) NULL,
  `currency` VARCHAR(50) NULL,
  `version` BIGINT NULL,
  `userCreated` INT NULL,
  PRIMARY KEY (`ID`),
  UNIQUE INDEX `userss` (`UserName` ASC));
SET FOREIGN_KEY_CHECKS = 1;;
