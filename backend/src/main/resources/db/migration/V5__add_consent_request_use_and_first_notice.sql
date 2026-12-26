-- A link can be used once; a replaced link is marked used too so only the newest works.
alter table consent_requests add column used_at timestamp with time zone;

-- First notice text. Notices cannot be edited, so the reviewed final wording goes in as a new version.
insert into consent_notices (version, text) values ('1.0',
'What we collect: your child''s name, email address, target exam and year, your name, email address and optional phone number, and your child''s test answers, scores and time taken.

Why: to run practice tests for JEE preparation and to show results and progress. We do not use this information for advertising or tracking, and we do not sell it.

Who sees it: the administrator of this platform and your child. Nobody else sees it unless the law requires it.

How to withdraw: ask the administrator, or reply to the email that carried this link, and consent is withdrawn. Your child then cannot take tests until you agree again.

By agreeing you confirm that you are the parent or lawful guardian of the student.');
