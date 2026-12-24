UPDATE cricket_matches
SET match_name = 'MI vs CSK',
    team1 = 'Mumbai Indians',
    team2 = 'Chennai Super Kings',
    result = CASE
        WHEN result LIKE '%Harbor Hawks%' OR result LIKE '%Summit Strikers%'
            THEN REPLACE(REPLACE(result, 'Harbor Hawks', 'Mumbai Indians'), 'Summit Strikers', 'Chennai Super Kings')
        ELSE result
    END
WHERE id = 'demo';

UPDATE match_innings
SET batting_team = CASE
        WHEN batting_team = 'Harbor Hawks' THEN 'Mumbai Indians'
        WHEN batting_team = 'Summit Strikers' THEN 'Chennai Super Kings'
        ELSE batting_team
    END,
    bowling_team = CASE
        WHEN bowling_team = 'Harbor Hawks' THEN 'Mumbai Indians'
        WHEN bowling_team = 'Summit Strikers' THEN 'Chennai Super Kings'
        ELSE bowling_team
    END,
    result = CASE
        WHEN result LIKE '%Harbor Hawks%' OR result LIKE '%Summit Strikers%'
            THEN REPLACE(REPLACE(result, 'Harbor Hawks', 'Mumbai Indians'), 'Summit Strikers', 'Chennai Super Kings')
        ELSE result
    END
WHERE match_id = 'demo';

UPDATE cricket_matches
SET match_name = 'RCB vs KKR',
    team1 = 'Royal Challengers Bengaluru',
    team2 = 'Kolkata Knight Riders',
    result = 'Royal Challengers Bengaluru won by 4 runs'
WHERE id = 'match-completed-1';

UPDATE match_innings
SET batting_team = 'Royal Challengers Bengaluru',
    bowling_team = 'Kolkata Knight Riders',
    result = 'Royal Challengers Bengaluru set a target of 177'
WHERE match_id = 'match-completed-1' AND innings_number = 1;

UPDATE match_innings
SET batting_team = 'Kolkata Knight Riders',
    bowling_team = 'Royal Challengers Bengaluru',
    result = 'Royal Challengers Bengaluru won by 4 runs'
WHERE match_id = 'match-completed-1' AND innings_number = 2;

UPDATE cricket_matches
SET match_name = 'SRH vs RR',
    team1 = 'Sunrisers Hyderabad',
    team2 = 'Rajasthan Royals',
    result = 'Rajasthan Royals won by 6 wickets'
WHERE id = 'match-completed-2';

UPDATE match_innings
SET batting_team = 'Sunrisers Hyderabad',
    bowling_team = 'Rajasthan Royals',
    result = 'Sunrisers Hyderabad set a target of 155'
WHERE match_id = 'match-completed-2' AND innings_number = 1;

UPDATE match_innings
SET batting_team = 'Rajasthan Royals',
    bowling_team = 'Sunrisers Hyderabad',
    result = 'Rajasthan Royals won by 6 wickets'
WHERE match_id = 'match-completed-2' AND innings_number = 2;

UPDATE cricket_matches
SET match_name = 'DC vs LSG',
    team1 = 'Delhi Capitals',
    team2 = 'Lucknow Super Giants'
WHERE id = 'match-upcoming-1';

UPDATE cricket_matches
SET match_name = 'GT vs PBKS',
    team1 = 'Gujarat Titans',
    team2 = 'Punjab Kings'
WHERE id = 'match-upcoming-2';
