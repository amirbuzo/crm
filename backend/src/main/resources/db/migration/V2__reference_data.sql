-- Reference data only. No fictional customers or credentials.

INSERT INTO states (code,description) SELECT 'AL','Albania' WHERE NOT EXISTS (SELECT 1 FROM states WHERE code='AL');

INSERT INTO states (code,description) SELECT 'HU','Hungary' WHERE NOT EXISTS (SELECT 1 FROM states WHERE code='HU');

INSERT INTO states (code,description) SELECT 'XK','Kosovo' WHERE NOT EXISTS (SELECT 1 FROM states WHERE code='XK');

INSERT INTO cities(description,stateid) SELECT 'Tirana',id FROM states WHERE code='AL' AND NOT EXISTS(SELECT 1 FROM cities WHERE description='Tirana');

INSERT INTO cities(description,stateid) SELECT 'Durres',id FROM states WHERE code='AL' AND NOT EXISTS(SELECT 1 FROM cities WHERE description='Durres');

INSERT INTO cities(description,stateid) SELECT 'Budapest',id FROM states WHERE code='HU' AND NOT EXISTS(SELECT 1 FROM cities WHERE description='Budapest');

INSERT INTO cities(description,stateid) SELECT 'Pristina',id FROM states WHERE code='XK' AND NOT EXISTS(SELECT 1 FROM cities WHERE description='Pristina');

INSERT INTO currency (code,description,userid,isdefault,deleted) SELECT 'EUR','Euro',1,1,0 WHERE NOT EXISTS (SELECT 1 FROM currency WHERE code='EUR');

INSERT INTO currency (code,description,userid,isdefault,deleted) SELECT 'ALL','Albanian lek',1,0,0 WHERE NOT EXISTS (SELECT 1 FROM currency WHERE code='ALL');

INSERT INTO currency (code,description,userid,isdefault,deleted) SELECT 'HUF','Hungarian forint',1,0,0 WHERE NOT EXISTS (SELECT 1 FROM currency WHERE code='HUF');

INSERT INTO currency (code,description,userid,isdefault,deleted) SELECT 'USD','US dollar',1,0,0 WHERE NOT EXISTS (SELECT 1 FROM currency WHERE code='USD');

INSERT INTO priorities (priorityname) SELECT 'Low' WHERE NOT EXISTS (SELECT 1 FROM priorities WHERE priorityname='Low');

INSERT INTO priorities (priorityname) SELECT 'Normal' WHERE NOT EXISTS (SELECT 1 FROM priorities WHERE priorityname='Normal');

INSERT INTO priorities (priorityname) SELECT 'High' WHERE NOT EXISTS (SELECT 1 FROM priorities WHERE priorityname='High');

INSERT INTO priorities (priorityname) SELECT 'Urgent' WHERE NOT EXISTS (SELECT 1 FROM priorities WHERE priorityname='Urgent');

INSERT INTO bussinesstypes (bussinesstype) SELECT 'Technology services' WHERE NOT EXISTS (SELECT 1 FROM bussinesstypes WHERE bussinesstype='Technology services');

INSERT INTO bussinesstypes (bussinesstype) SELECT 'Retail and distribution' WHERE NOT EXISTS (SELECT 1 FROM bussinesstypes WHERE bussinesstype='Retail and distribution');

INSERT INTO bussinesstypes (bussinesstype) SELECT 'Manufacturing' WHERE NOT EXISTS (SELECT 1 FROM bussinesstypes WHERE bussinesstype='Manufacturing');

INSERT INTO bussinesstypes (bussinesstype) SELECT 'Professional services' WHERE NOT EXISTS (SELECT 1 FROM bussinesstypes WHERE bussinesstype='Professional services');

INSERT INTO aims (aimdescription) SELECT 'Technical support' WHERE NOT EXISTS (SELECT 1 FROM aims WHERE aimdescription='Technical support');

INSERT INTO aims (aimdescription) SELECT 'Account review' WHERE NOT EXISTS (SELECT 1 FROM aims WHERE aimdescription='Account review');

INSERT INTO aims (aimdescription) SELECT 'Product demonstration' WHERE NOT EXISTS (SELECT 1 FROM aims WHERE aimdescription='Product demonstration');

INSERT INTO aims (aimdescription) SELECT 'Contract renewal' WHERE NOT EXISTS (SELECT 1 FROM aims WHERE aimdescription='Contract renewal');

INSERT INTO claims (claimdescription) SELECT 'Technical incident' WHERE NOT EXISTS (SELECT 1 FROM claims WHERE claimdescription='Technical incident');

INSERT INTO claims (claimdescription) SELECT 'Billing inquiry' WHERE NOT EXISTS (SELECT 1 FROM claims WHERE claimdescription='Billing inquiry');

INSERT INTO claims (claimdescription) SELECT 'Service request' WHERE NOT EXISTS (SELECT 1 FROM claims WHERE claimdescription='Service request');

INSERT INTO claims (claimdescription) SELECT 'Product question' WHERE NOT EXISTS (SELECT 1 FROM claims WHERE claimdescription='Product question');

INSERT INTO contracttypes (description) SELECT 'Annual support' WHERE NOT EXISTS (SELECT 1 FROM contracttypes WHERE description='Annual support');

INSERT INTO contracttypes (description) SELECT 'Software subscription' WHERE NOT EXISTS (SELECT 1 FROM contracttypes WHERE description='Software subscription');

INSERT INTO contracttypes (description) SELECT 'Professional services' WHERE NOT EXISTS (SELECT 1 FROM contracttypes WHERE description='Professional services');

INSERT INTO interactioncategories (description) SELECT 'Customer support' WHERE NOT EXISTS (SELECT 1 FROM interactioncategories WHERE description='Customer support');

INSERT INTO interactioncategories (description) SELECT 'Sales meeting' WHERE NOT EXISTS (SELECT 1 FROM interactioncategories WHERE description='Sales meeting');

INSERT INTO interactioncategories (description) SELECT 'Account management' WHERE NOT EXISTS (SELECT 1 FROM interactioncategories WHERE description='Account management');

INSERT INTO interactionservicetypes (description) SELECT 'Phone call' WHERE NOT EXISTS (SELECT 1 FROM interactionservicetypes WHERE description='Phone call');

INSERT INTO interactionservicetypes (description) SELECT 'Email' WHERE NOT EXISTS (SELECT 1 FROM interactionservicetypes WHERE description='Email');

INSERT INTO interactionservicetypes (description) SELECT 'On-site visit' WHERE NOT EXISTS (SELECT 1 FROM interactionservicetypes WHERE description='On-site visit');

INSERT INTO interactionservicetypes (description) SELECT 'Video meeting' WHERE NOT EXISTS (SELECT 1 FROM interactionservicetypes WHERE description='Video meeting');

INSERT INTO potentialcontactcategories (description) SELECT 'Decision maker' WHERE NOT EXISTS (SELECT 1 FROM potentialcontactcategories WHERE description='Decision maker');

INSERT INTO potentialcontactcategories (description) SELECT 'Technical evaluator' WHERE NOT EXISTS (SELECT 1 FROM potentialcontactcategories WHERE description='Technical evaluator');

INSERT INTO potentialcontactcategories (description) SELECT 'Procurement' WHERE NOT EXISTS (SELECT 1 FROM potentialcontactcategories WHERE description='Procurement');

INSERT INTO eventcategories (description) SELECT 'Discovery call' WHERE NOT EXISTS (SELECT 1 FROM eventcategories WHERE description='Discovery call');

INSERT INTO eventcategories (description) SELECT 'Product demonstration' WHERE NOT EXISTS (SELECT 1 FROM eventcategories WHERE description='Product demonstration');

INSERT INTO eventcategories (description) SELECT 'Follow-up' WHERE NOT EXISTS (SELECT 1 FROM eventcategories WHERE description='Follow-up');

INSERT INTO referenca (description) SELECT 'Website inquiry' WHERE NOT EXISTS (SELECT 1 FROM referenca WHERE description='Website inquiry');

INSERT INTO referenca (description) SELECT 'Customer referral' WHERE NOT EXISTS (SELECT 1 FROM referenca WHERE description='Customer referral');

INSERT INTO referenca (description) SELECT 'Industry event' WHERE NOT EXISTS (SELECT 1 FROM referenca WHERE description='Industry event');
