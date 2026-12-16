-- Isolated disposable PostgreSQL only; never apply this file to crm.
CREATE TABLE users(id integer PRIMARY KEY,isactive boolean NOT NULL,tokenversion integer NOT NULL,userpass text);
CREATE TABLE roles(id integer PRIMARY KEY,name text,isactive boolean);
CREATE TABLE user_roles(userid integer,role integer);
CREATE TABLE userrights(id integer PRIMARY KEY,name text,isactive boolean);
CREATE TABLE userpermission(id integer PRIMARY KEY,userrefid integer,rightrefid integer,readright boolean,isactive boolean);
CREATE TABLE userentitypermission(id integer PRIMARY KEY,userrefid integer,resource text,entityid integer,readright boolean,isactive boolean);
CREATE TABLE clients(id integer PRIMARY KEY,clientname text,isactive boolean,nipt text,address text,city integer,legalstatus text,phone text,mobilephone text,email text,clientsincedate timestamp);
CREATE TABLE contactclients(id integer PRIMARY KEY,clientid integer,isactive boolean);
CREATE TABLE cities(id integer PRIMARY KEY,description text,stateid integer,isactive boolean);
CREATE TABLE states(id integer PRIMARY KEY,description text,isactive boolean);
CREATE TABLE potentialclients(id integer PRIMARY KEY,name text,status integer,createddate timestamp,isactive boolean,address text,email text,phone text,mobilephone text);
CREATE TABLE currency(id integer PRIMARY KEY,code text,isactive boolean);
CREATE TABLE contracts(id integer PRIMARY KEY,clientid integer,datestarted timestamp,datefinished timestamp,status integer,contractvalue numeric,currency integer,isactive boolean);
CREATE TABLE interactionservices(id integer PRIMARY KEY,clientcontactid integer,userdescription text,datestarted timestamp,datefinished timestamp,status integer,isactive boolean,place integer);
CREATE TABLE interactionlogs(id integer PRIMARY KEY,interactionid integer,note text,createddate timestamp,timeperiod double precision,isactive boolean,userid integer,interactionstatus integer,interactiontype integer);
CREATE TABLE requests(id integer PRIMARY KEY,clientcontactid integer,description text,createddate timestamp,status integer,isactive boolean);
INSERT INTO users VALUES(1,true,0,'DO_NOT_EXPOSE_PASSWORD'),(2,true,0,'DO_NOT_EXPOSE_PASSWORD');
INSERT INTO roles VALUES(1,'CRM_SERVICE',true);
INSERT INTO user_roles VALUES(1,1),(2,1);
INSERT INTO userrights VALUES(1,'interactionlogs',true),(2,'requests',true),(3,'clients',true);
INSERT INTO userentitypermission VALUES(1,1,'clients',1,true,true),(2,2,'clients',2,true,true);
INSERT INTO cities VALUES(1,'Tirana',1,true),(2,'Durres',1,true);
INSERT INTO states VALUES(1,'Albania',true);
INSERT INTO clients(id,clientname,isactive,nipt,address,city,legalstatus,phone,mobilephone,email,clientsincedate) VALUES
 (1,'Alpha Client',true,'0000123','Blloku',1,'SHPK','111','222','alpha@example.test',current_date-30),
 (2,'BETA_PRIVATE_CLIENT',true,'BETA-2','Durres',2,'SHA','333','444','beta@example.test',current_date-30),
 (3,'Gamma Quiet Client',true,'G-3','Tirana Center',1,'SHPK','555','666','gamma@example.test',current_date-5),
 (4,'Inactive Client',false,'I-4','Inactive',1,'SHA','777','888','inactive@example.test',current_date-30);
INSERT INTO potentialclients VALUES(1,'Prospect Early',1,current_date-2,true,'Tirana','early@example.test','111','222'),(2,'Prospect Mature',2,current_date,true,'Durres','mature@example.test','333','444'),(3,'Prospect Archived',2,current_date,false,'Tirana','archived@example.test','555','666');
INSERT INTO contactclients VALUES(10,1,true),(20,2,true);
INSERT INTO contactclients VALUES(30,3,true);
INSERT INTO currency VALUES(1,'EUR',true),(2,'USD',true);
INSERT INTO contracts VALUES(11,1,current_date-10,current_date+100,0,12000,1,true),(12,1,current_date-10,current_date+100,0,2000,2,true),(22,2,current_date-10,current_date+100,0,99000,1,true),(33,3,current_date,current_date,0,100,1,true);
INSERT INTO interactionservices SELECT 100+n,10,'Alpha service '||n,current_date-n,current_date-n+interval '1 hour',2,true,1 FROM generate_series(0,4)n;
INSERT INTO interactionservices VALUES(200,20,'BETA_PRIVATE_SERVICE',current_date,current_date+1,0,true,0),(300,10,'Old Alpha service',current_date-90,current_date-89,2,true,1);
INSERT INTO interactionlogs VALUES(101,100,'Alpha follow-up completed',current_date,1.5,true,1,1,1),(102,300,'Recent note on older interaction',current_date,0.5,true,1,0,1),(201,200,'BETA_PRIVATE_NOTE',current_date,2,true,2,1,1);
INSERT INTO requests VALUES(1001,10,'Alpha open request',current_date,0,true),(1002,10,'Alpha closed request',current_date,2,true),(2001,20,'BETA_PRIVATE_REQUEST',current_date,0,true);
