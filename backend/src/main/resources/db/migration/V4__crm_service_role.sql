INSERT INTO roles(name,description,isactive)
SELECT 'CRM_SERVICE','Company, client, contract, claim and service operations',true
WHERE NOT EXISTS(SELECT 1 FROM roles WHERE name='CRM_SERVICE');
