-- Fix null values in completed column
UPDATE progress SET completed = false WHERE completed IS NULL;
