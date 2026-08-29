-- Demo content: 10 authors, 10 published articles, cross-likes and comments.
-- All seeded accounts share the password: Password123!

-- ============ USERS ============

INSERT INTO users (username, email, password, role, enabled, created_at, updated_at, display_name, bio)
VALUES ('yasmine_elamrani', 'yasmine.elamrani@example.com',
        '$2a$10$kabcmFwdqbpQtg4zt5utq.K4bQL5j/2tBnKfEjVwM9MoA4raFNUMy', 'AUTHOR', TRUE,
        TIMESTAMP '2026-07-20 09:00:00', TIMESTAMP '2026-07-20 09:00:00',
        'Yasmine El Amrani', 'Storyteller chasing blue alleys and good light. Based in Chefchaouen, currently obsessed with mint tea.');

INSERT INTO users (username, email, password, role, enabled, created_at, updated_at, display_name, bio)
VALUES ('omar_benjelloun', 'omar.benjelloun@example.com',
        '$2a$10$kabcmFwdqbpQtg4zt5utq.K4bQL5j/2tBnKfEjVwM9MoA4raFNUMy', 'AUTHOR', TRUE,
        TIMESTAMP '2026-07-20 09:05:00', TIMESTAMP '2026-07-20 09:05:00',
        'Omar Benjelloun', 'Backend engineer. Professional rubber-duck debugger. Still afraid of git rebase.');

INSERT INTO users (username, email, password, role, enabled, created_at, updated_at, display_name, bio)
VALUES ('salma_idrissi', 'salma.idrissi@example.com',
        '$2a$10$kabcmFwdqbpQtg4zt5utq.K4bQL5j/2tBnKfEjVwM9MoA4raFNUMy', 'AUTHOR', TRUE,
        TIMESTAMP '2026-07-20 09:10:00', TIMESTAMP '2026-07-20 09:10:00',
        'Salma Idrissi', 'Solo traveler, obsessive journal-keeper, professional over-packer (working on it).');

INSERT INTO users (username, email, password, role, enabled, created_at, updated_at, display_name, bio)
VALUES ('youssef_chraibi', 'youssef.chraibi@example.com',
        '$2a$10$kabcmFwdqbpQtg4zt5utq.K4bQL5j/2tBnKfEjVwM9MoA4raFNUMy', 'AUTHOR', TRUE,
        TIMESTAMP '2026-07-20 09:15:00', TIMESTAMP '2026-07-20 09:15:00',
        'Youssef Chraibi', 'Full-stack developer. Talks to his code. The code does not answer back.');

INSERT INTO users (username, email, password, role, enabled, created_at, updated_at, display_name, bio)
VALUES ('fz_bennani', 'fz.bennani@example.com',
        '$2a$10$kabcmFwdqbpQtg4zt5utq.K4bQL5j/2tBnKfEjVwM9MoA4raFNUMy', 'AUTHOR', TRUE,
        TIMESTAMP '2026-07-20 09:20:00', TIMESTAMP '2026-07-20 09:20:00',
        'Fatima Zahra Bennani', 'Collector of small moments. Big believer in showing up for people.');

INSERT INTO users (username, email, password, role, enabled, created_at, updated_at, display_name, bio)
VALUES ('karim_alaoui', 'karim.alaoui@example.com',
        '$2a$10$kabcmFwdqbpQtg4zt5utq.K4bQL5j/2tBnKfEjVwM9MoA4raFNUMy', 'AUTHOR', TRUE,
        TIMESTAMP '2026-07-20 09:25:00', TIMESTAMP '2026-07-20 09:25:00',
        'Karim Alaoui', 'Musician on weekends, product manager on weekdays, mediocre at both according to his mother.');

INSERT INTO users (username, email, password, role, enabled, created_at, updated_at, display_name, bio)
VALUES ('nadia_tazi', 'nadia.tazi@example.com',
        '$2a$10$kabcmFwdqbpQtg4zt5utq.K4bQL5j/2tBnKfEjVwM9MoA4raFNUMy', 'AUTHOR', TRUE,
        TIMESTAMP '2026-07-20 09:30:00', TIMESTAMP '2026-07-20 09:30:00',
        'Nadia Tazi', 'Says yes more than she should. Currently learning to say no. Still working on it.');

INSERT INTO users (username, email, password, role, enabled, created_at, updated_at, display_name, bio)
VALUES ('hamza_ouahbi', 'hamza.ouahbi@example.com',
        '$2a$10$kabcmFwdqbpQtg4zt5utq.K4bQL5j/2tBnKfEjVwM9MoA4raFNUMy', 'AUTHOR', TRUE,
        TIMESTAMP '2026-07-20 09:35:00', TIMESTAMP '2026-07-20 09:35:00',
        'Hamza Ouahbi', 'Indie developer shipping small, scary things into the world.');

INSERT INTO users (username, email, password, role, enabled, created_at, updated_at, display_name, bio)
VALUES ('sara_berrada', 'sara.berrada@example.com',
        '$2a$10$kabcmFwdqbpQtg4zt5utq.K4bQL5j/2tBnKfEjVwM9MoA4raFNUMy', 'AUTHOR', TRUE,
        TIMESTAMP '2026-07-20 09:40:00', TIMESTAMP '2026-07-20 09:40:00',
        'Sara Berrada', 'Poet at heart, project manager by trade, night-owl by nature.');

INSERT INTO users (username, email, password, role, enabled, created_at, updated_at, display_name, bio)
VALUES ('amine_fassi', 'amine.fassi@example.com',
        '$2a$10$kabcmFwdqbpQtg4zt5utq.K4bQL5j/2tBnKfEjVwM9MoA4raFNUMy', 'AUTHOR', TRUE,
        TIMESTAMP '2026-07-20 09:45:00', TIMESTAMP '2026-07-20 09:45:00',
        'Amine Fassi', 'Learns everything the hard way. Writes about it afterward.');

-- ============ DEFAULT COLLECTIONS (mirrors what /auth/register creates) ============

INSERT INTO collections (user_id, name, is_default, created_at)
SELECT id, 'Favorites', TRUE, created_at FROM users WHERE username IN (
    'yasmine_elamrani', 'omar_benjelloun', 'salma_idrissi', 'youssef_chraibi', 'fz_bennani',
    'karim_alaoui', 'nadia_tazi', 'hamza_ouahbi', 'sara_berrada', 'amine_fassi'
);

-- ============ ARTICLES ============

INSERT INTO articles (title, slug, excerpt, content, cover_image_url, status, comments_enabled,
                       created_at, published_at, updated_at, author_id, category_id)
VALUES (
    'The Night Chefchaouen Turned Blue for Me',
    'the-night-chefchaouen-turned-blue-for-me',
    'A local festival, a stranger''s tea, and the night I finally understood why people fall in love with this city.',
    'I have lived in Chefchaouen for three years and I still stop mid-step some evenings, struck stupid by how blue everything is. But last week was different. The neighborhood association threw its annual end-of-summer gathering in the small square near my building, the one with the crooked lemon tree, and for one night the whole street smelled like grilled corn and orange blossom water.

An older woman I had never spoken to pulled me by the sleeve and sat me down at her folding table like she had been saving the seat for me all year. She poured mint tea from a height I could never manage without scalding someone, and told me about the Chefchaouen of forty years ago, before the tourists, before the blue was famous, when it was just the color they painted their doors to keep mosquitoes away.

We talked until the musicians started, three men with a guembri and a bendir who did not so much play a rhythm as summon one. Kids ran between the tables. Someone''s grandmother danced first, which gave everyone else permission. I did not take a single photo, which is rare for me, and I think that is exactly why I remember it so clearly.

I moved here chasing a color. I stayed, I am realizing, for nights like this one, that have nothing to do with blue at all.',
    'https://picsum.photos/seed/chefchaouen-blue-night/1200/800',
    'PUBLISHED', TRUE,
    TIMESTAMP '2026-08-05 09:15:00', TIMESTAMP '2026-08-05 09:15:00', TIMESTAMP '2026-08-05 09:15:00',
    (SELECT id FROM users WHERE username = 'yasmine_elamrani'),
    (SELECT id FROM categories WHERE name = 'Personal Essays')
);

INSERT INTO articles (title, slug, excerpt, content, cover_image_url, status, comments_enabled,
                       created_at, published_at, updated_at, author_id, category_id)
VALUES (
    'My First Line of Code Broke Production (And Taught Me Everything)',
    'my-first-line-of-code-broke-production',
    'Three weeks into my first internship, I shipped a one-line fix straight to production. It went about as well as you think.',
    'It was my third week as an intern, and I had just been handed my first real ticket: change a discount label from "10% OFF" to "SALE". One line. I did not even open a branch properly, I am fairly sure I edited the file directly on what I thought was my local environment. It was not.

Fifteen minutes later, the checkout page returned a blank white screen for every single user. I did not know that yet. What I did know was that Slack had gone very, very quiet, which in hindsight is the loudest possible warning sign.

My team lead, a woman named Houda who I am now convinced has never panicked in her life, rolled back the deploy in under two minutes while asking me, calmly, whether I had run the test suite. I had not known there was a test suite. I spent the rest of that afternoon convinced I was about to be fired, silently rehearsing an apology in three languages.

Nobody fired me. Houda sat with me instead and walked through what a staging environment was, what CI actually checked, and why "it is just one line" is the most dangerous sentence in software. Two years later I still think about that blank white screen every time I am tempted to skip a test. It was the most expensive lesson of my career, and also, weirdly, the one I am most grateful for.',
    'https://picsum.photos/seed/broke-production-day-one/1200/800',
    'PUBLISHED', TRUE,
    TIMESTAMP '2026-08-07 14:30:00', TIMESTAMP '2026-08-07 14:30:00', TIMESTAMP '2026-08-07 14:30:00',
    (SELECT id FROM users WHERE username = 'omar_benjelloun'),
    (SELECT id FROM categories WHERE name = 'Technology')
);

INSERT INTO articles (title, slug, excerpt, content, cover_image_url, status, comments_enabled,
                       created_at, published_at, updated_at, author_id, category_id)
VALUES (
    'Solo in Lisbon: What Nobody Tells You About Traveling Alone',
    'solo-in-lisbon-what-nobody-tells-you',
    'I booked the flight at 2am out of pure stubbornness. Four days later I understood why everyone who travels alone tries to convince you to do it too.',
    'I almost cancelled the trip three times. Once at the airport, once in the taxi, and once standing in the doorway of my Airbnb in Alfama, jet-lagged and suddenly furious with myself for thinking I could do this. Eating alone still felt, at twenty-six, like something to be embarrassed about.

The first dinner was the hardest. I sat at a tiny tasca with a paperback I was not really reading, painfully aware of every table around me having a conversation I was not part of. The owner, an older man who clearly ran this restaurant with his whole chest, brought me a second custard tart I had not ordered and said only, "porque sim." Because yes. No other explanation offered.

By the third day something had loosened. I got lost on purpose in the Alfama alleys, climbed to a miradouro I found by accident, and sat there for two hours watching the trams do their impossible turns below. Nobody was waiting for me to be done looking. Nobody needed me to explain why I wanted another twenty minutes.

I came home and immediately started a savings folder labeled "next solo trip." Not because Lisbon fixed something in me, but because it turns out the fear was the whole obstacle, and it is a much smaller thing once you are standing on the other side of it, tart in hand.',
    'https://picsum.photos/seed/solo-lisbon-alfama/1200/800',
    'PUBLISHED', TRUE,
    TIMESTAMP '2026-08-09 11:00:00', TIMESTAMP '2026-08-09 11:00:00', TIMESTAMP '2026-08-09 11:00:00',
    (SELECT id FROM users WHERE username = 'salma_idrissi'),
    (SELECT id FROM categories WHERE name = 'Travel')
);

INSERT INTO articles (title, slug, excerpt, content, cover_image_url, status, comments_enabled,
                       created_at, published_at, updated_at, author_id, category_id)
VALUES (
    'Debugging at 3 AM: A Love Letter to Terrible Code',
    'debugging-at-3am-a-love-letter-to-terrible-code',
    'Six hours, four increasingly unhinged theories, and one missing semicolon. This is the story of the bug that almost broke me.',
    'By midnight I was convinced it was a race condition. By 1am I had decided the framework itself was broken and started drafting a strongly worded GitHub issue I never posted. By 2am I was questioning whether JavaScript, as a language, had ever truly worked for anyone, ever, ever, ever.

The bug was simple, in the way that the worst bugs always are: a function that should have run once was running twice, silently doubling a number deep in an invoice calculation. I added seventeen console.logs. I removed sixteen of them. I renamed a variable out of pure spite, as if the variable itself had done something wrong.

At 2:47am, half-asleep, scrolling past the same forty lines for the hundredth time, I saw it. A missing semicolon two functions above the one I had been staring at, causing an automatic semicolon insertion I did not expect, chaining two statements I had assumed were separate. One character. Six hours.

I did not feel triumphant. I felt the specific, slightly deranged calm of someone who has stared into the abyss and the abyss, it turns out, was just a typo. I made tea, fixed the semicolon, watched the tests go green, and sat there grinning at my screen like an idiot at three in the morning. I would not trade that feeling for almost anything. Almost.',
    'https://picsum.photos/seed/debugging-3am-semicolon/1200/800',
    'PUBLISHED', TRUE,
    TIMESTAMP '2026-08-11 22:45:00', TIMESTAMP '2026-08-11 22:45:00', TIMESTAMP '2026-08-11 22:45:00',
    (SELECT id FROM users WHERE username = 'youssef_chraibi'),
    (SELECT id FROM categories WHERE name = 'Technology')
);

INSERT INTO articles (title, slug, excerpt, content, cover_image_url, status, comments_enabled,
                       created_at, published_at, updated_at, author_id, category_id)
VALUES (
    'The Wedding That Reminded Me Why I Write',
    'the-wedding-that-reminded-me-why-i-write',
    'Henna, drums, my grandmother dancing barefoot on a rooftop in Fes, and the quiet moment afterward that sent me straight home to my notebook.',
    'My cousin got married in Fes last month, in the old medina, in a house so old the walls curved slightly with age. The negafa dressed her in three different caftans over the course of the night, each one heavier and more embroidered than the last, and every time she reappeared the whole room made the same collective sound, somewhere between a gasp and a cheer.

What I did not expect was my grandmother. Eighty-one years old, she took her shoes off around midnight and danced to the drums with both arms raised, laughing at something none of us could hear, surrounded by women forty and fifty years younger who could barely keep up with her. I have never loved her more than in that exact moment, and I have loved her my whole life.

Later, past 2am, I slipped up to the rooftop alone to escape the noise for a minute. Fes spread out below me, still lit in patches, still faintly humming with music from three other weddings happening somewhere in the medina that same night. I sat on the ledge and just breathed it in.

I went home the next morning and wrote for four hours straight, longer than I had written in months. Not about the wedding exactly. About my grandmother''s bare feet on the tile, about joy that insists on being loud. That is what I write toward, always. I had just forgotten for a while.',
    'https://picsum.photos/seed/fes-wedding-rooftop/1200/800',
    'PUBLISHED', TRUE,
    TIMESTAMP '2026-08-13 18:20:00', TIMESTAMP '2026-08-13 18:20:00', TIMESTAMP '2026-08-13 18:20:00',
    (SELECT id FROM users WHERE username = 'fz_bennani'),
    (SELECT id FROM categories WHERE name = 'Personal Essays')
);

INSERT INTO articles (title, slug, excerpt, content, cover_image_url, status, comments_enabled,
                       created_at, published_at, updated_at, author_id, category_id)
VALUES (
    'Four Chords and a Broken Guitar String',
    'four-chords-and-a-broken-guitar-string',
    'My first open mic lasted ninety seconds before disaster struck. What happened next surprised absolutely everyone, including me.',
    'I had practiced the same three-minute song for six weeks. Four chords, nothing fancy, just enough to carry a melody I had been humming in the shower since March. I signed up for the open mic on a Tuesday and spent the following Tuesday convinced I would cancel, right up until my name got called and my legs, apparently on their own initiative, walked me to the small stage anyway.

Ninety seconds in, my high E string snapped with a sound like a tiny gunshot. I froze. The bar, which had been politely half-listening, went fully silent in that specific way that makes a silence louder than noise. I remember thinking, with total clarity, that I had exactly one second to decide whether this night ended in humiliation or something else.

I kept singing. No guitar, just my voice, slightly off-key and shaking, finishing the last verse a cappella to a room that had gone from indifferent to completely still. When I hit the last note there was this pause, and then the whole bar clapped like I had planned the entire thing.

I did not plan it. I have since learned that almost nothing worth doing goes according to plan, and that the version of the story people remember is rarely the clean one. I bought new strings the next morning. I have not been nervous on a stage since.',
    'https://picsum.photos/seed/open-mic-broken-string/1200/800',
    'PUBLISHED', TRUE,
    TIMESTAMP '2026-08-15 20:10:00', TIMESTAMP '2026-08-15 20:10:00', TIMESTAMP '2026-08-15 20:10:00',
    (SELECT id FROM users WHERE username = 'karim_alaoui'),
    (SELECT id FROM categories WHERE name = 'Personal Essays')
);

INSERT INTO articles (title, slug, excerpt, content, cover_image_url, status, comments_enabled,
                       created_at, published_at, updated_at, author_id, category_id)
VALUES (
    'The Year I Said Yes to Everything',
    'the-year-i-said-yes-to-everything',
    'A pottery class, a half-marathon, a stranger''s wedding in a city I had never visited. This is what happened when I stopped saying "maybe next time."',
    'It started as a joke with a friend over coffee: what if, for one year, I said yes to every invitation that did not put me in actual danger? She dared me. I am stubborn enough that a dare is basically a legal contract, so I agreed on the spot, immediately regretting it before my coffee had even gone cold.

I said yes to a pottery class I had zero interest in and ended up making four lopsided bowls I still use every day. I said yes to running a half-marathon with a coworker I barely knew, which nearly killed me around kilometer sixteen but also gave me one of my closest friendships. I said yes to a wedding invitation from someone I had met exactly once, in a city three hours away, and danced until 3am with people whose names I still do not fully remember.

Not every yes was a good idea. I said yes to a business proposal I should have said no to, and it cost me both money and two months of stress I did not need. Yes is not a magic word. But it did teach me how much of my life had been shaped by a reflexive no, a no that was really just fear wearing a more respectable outfit.

These days I say no plenty. But I say it on purpose now, not by default. That distinction turned out to be the entire point.',
    'https://picsum.photos/seed/the-year-i-said-yes/1200/800',
    'PUBLISHED', TRUE,
    TIMESTAMP '2026-08-17 08:40:00', TIMESTAMP '2026-08-17 08:40:00', TIMESTAMP '2026-08-17 08:40:00',
    (SELECT id FROM users WHERE username = 'nadia_tazi'),
    (SELECT id FROM categories WHERE name = 'Life Lessons')
);

INSERT INTO articles (title, slug, excerpt, content, cover_image_url, status, comments_enabled,
                       created_at, published_at, updated_at, author_id, category_id)
VALUES (
    'What Shipping My First App Taught Me About Fear',
    'what-shipping-my-first-app-taught-me-about-fear',
    'A year of building in secret, one terrifying click to publish, and the strange silence that followed.',
    'I built the first version of my app in secret for almost a year. Not because I was ashamed of it, exactly, but because as long as nobody knew it existed, it could not fail in front of anyone. It could stay perfect and unfinished forever, which felt safer than finished and imperfect.

The night I finally submitted it for review, my hands were actually shaking, which I found almost funny given that I was sitting alone at my kitchen table doing something no more dangerous than clicking a button. I did not sleep well. I kept refreshing my email like it might reveal something new every four minutes.

Approval came through two days later, quietly, no fireworks, just a small notification I almost missed. I braced for the flood of downloads and feedback I had been dreading and fantasizing about in equal measure. Instead: silence. Nine downloads in the first week, mostly friends being kind. It was almost anticlimactic, after a year of dread, to be met with such a small, ordinary sound.

Then, on day eleven, a stranger emailed me a bug report, polite and detailed, clearly someone who actually used the thing and wanted it to be better. I read that email four times. That stranger, more than any app store approval, was the moment it became real. Fear had built an entire year-long case for staying hidden. It turned out to be almost entirely wrong.',
    'https://picsum.photos/seed/shipping-first-app-fear/1200/800',
    'PUBLISHED', TRUE,
    TIMESTAMP '2026-08-19 16:05:00', TIMESTAMP '2026-08-19 16:05:00', TIMESTAMP '2026-08-19 16:05:00',
    (SELECT id FROM users WHERE username = 'hamza_ouahbi'),
    (SELECT id FROM categories WHERE name = 'Technology')
);

INSERT INTO articles (title, slug, excerpt, content, cover_image_url, status, comments_enabled,
                       created_at, published_at, updated_at, author_id, category_id)
VALUES (
    'Marrakech at Midnight: Notes from a Rooftop I Didn''t Want to Leave',
    'marrakech-at-midnight-notes-from-a-rooftop',
    'The drummers in Jemaa el-Fna were still going at 1am. So were we, six strangers who had met that afternoon, none of us in any hurry to say goodnight.',
    'We met at breakfast, the way you do in riads, six of us from four different countries sharing one long table because the owner insisted it was more fun that way. By dinner we had somehow become the kind of group that finishes each other''s sentences, which is either the magic of travel or the magic of good tagine. Possibly both.

Someone suggested the rooftop of a restaurant overlooking the square, and none of us needed convincing twice. Below us, Jemaa el-Fna was doing what it does every single night: storytellers gathering small crowds, drummers keeping a rhythm that never fully stopped, smoke rising off a hundred grills in thin silver ribbons under the streetlights.

We talked about nothing important for hours. Someone''s terrible ex. Someone''s dream of quitting their job to open a bakery. The mint tea kept coming, unasked, the way it always does here, poured from far too high by a waiter who had clearly performed this exact trick ten thousand times.

By 1am the drummers were still going and none of us had moved. I remember thinking, quite clearly, that I did not want this specific hour to end, that some nights are simply too good to rush toward morning. We exchanged numbers we would mostly never use, hugged like old friends, and I climbed into bed at 3am still smiling at the ceiling.',
    'https://picsum.photos/seed/marrakech-midnight-rooftop/1200/800',
    'PUBLISHED', TRUE,
    TIMESTAMP '2026-08-21 23:30:00', TIMESTAMP '2026-08-21 23:30:00', TIMESTAMP '2026-08-21 23:30:00',
    (SELECT id FROM users WHERE username = 'sara_berrada'),
    (SELECT id FROM categories WHERE name = 'Travel')
);

INSERT INTO articles (title, slug, excerpt, content, cover_image_url, status, comments_enabled,
                       created_at, published_at, updated_at, author_id, category_id)
VALUES (
    'The Souk Taught Me to Negotiate With Life',
    'the-souk-taught-me-to-negotiate-with-life',
    'I am, by any honest measure, terrible at haggling. An old lamp seller in the Marrakech souk decided to fix that, whether I wanted him to or not.',
    'I have lived near a souk my entire life and I am still, embarrassingly, bad at haggling. I either cave in the first thirty seconds or overcorrect and insult someone by lowballing them into visible offense. There is no middle setting on me, apparently, only these two malfunctions.

Last month I was trying to buy a brass lamp for my mother''s birthday, and the seller, an older man with the patience of someone who has done this exact dance ten thousand times, watched me fumble through my usual routine with open amusement. He named a price. I agreed instantly, which made him actually put the lamp down and look at me properly for the first time.

"You are supposed to argue with me," he said, not unkindly. He then spent the next twenty minutes teaching me, unprompted, like I was an apprentice he had not asked for. Never take the first price, not because it is a scam, but because the offer and the counter-offer are themselves a kind of conversation, a way of taking each other seriously. Walking away is not rude. Walking away is information.

I bought the lamp for less than his first price and more than I would have dared offer on my own, and I left thinking about all the places in my life where I take whatever is first offered because negotiating feels impolite. My salary. My deadlines. My own limits, honestly. He was selling me a lamp. I think he actually sold me something else entirely.',
    'https://picsum.photos/seed/souk-lamp-negotiation/1200/800',
    'PUBLISHED', TRUE,
    TIMESTAMP '2026-08-23 12:50:00', TIMESTAMP '2026-08-23 12:50:00', TIMESTAMP '2026-08-23 12:50:00',
    (SELECT id FROM users WHERE username = 'amine_fassi'),
    (SELECT id FROM categories WHERE name = 'Life Lessons')
);

-- ============ ARTICLE TAGS ============

INSERT INTO article_tags (article_id, tag_id) VALUES (
    (SELECT id FROM articles WHERE slug = 'the-night-chefchaouen-turned-blue-for-me'),
    (SELECT id FROM tags WHERE name = 'memoir'));
INSERT INTO article_tags (article_id, tag_id) VALUES (
    (SELECT id FROM articles WHERE slug = 'the-night-chefchaouen-turned-blue-for-me'),
    (SELECT id FROM tags WHERE name = 'gratitude'));

INSERT INTO article_tags (article_id, tag_id) VALUES (
    (SELECT id FROM articles WHERE slug = 'my-first-line-of-code-broke-production'),
    (SELECT id FROM tags WHERE name = 'beginnings'));
INSERT INTO article_tags (article_id, tag_id) VALUES (
    (SELECT id FROM articles WHERE slug = 'my-first-line-of-code-broke-production'),
    (SELECT id FROM tags WHERE name = 'humor'));

INSERT INTO article_tags (article_id, tag_id) VALUES (
    (SELECT id FROM articles WHERE slug = 'solo-in-lisbon-what-nobody-tells-you'),
    (SELECT id FROM tags WHERE name = 'travel-diary'));
INSERT INTO article_tags (article_id, tag_id) VALUES (
    (SELECT id FROM articles WHERE slug = 'solo-in-lisbon-what-nobody-tells-you'),
    (SELECT id FROM tags WHERE name = 'beginnings'));

INSERT INTO article_tags (article_id, tag_id) VALUES (
    (SELECT id FROM articles WHERE slug = 'debugging-at-3am-a-love-letter-to-terrible-code'),
    (SELECT id FROM tags WHERE name = 'humor'));
INSERT INTO article_tags (article_id, tag_id) VALUES (
    (SELECT id FROM articles WHERE slug = 'debugging-at-3am-a-love-letter-to-terrible-code'),
    (SELECT id FROM tags WHERE name = 'reflection'));

INSERT INTO article_tags (article_id, tag_id) VALUES (
    (SELECT id FROM articles WHERE slug = 'the-wedding-that-reminded-me-why-i-write'),
    (SELECT id FROM tags WHERE name = 'memoir'));
INSERT INTO article_tags (article_id, tag_id) VALUES (
    (SELECT id FROM articles WHERE slug = 'the-wedding-that-reminded-me-why-i-write'),
    (SELECT id FROM tags WHERE name = 'gratitude'));

INSERT INTO article_tags (article_id, tag_id) VALUES (
    (SELECT id FROM articles WHERE slug = 'four-chords-and-a-broken-guitar-string'),
    (SELECT id FROM tags WHERE name = 'humor'));
INSERT INTO article_tags (article_id, tag_id) VALUES (
    (SELECT id FROM articles WHERE slug = 'four-chords-and-a-broken-guitar-string'),
    (SELECT id FROM tags WHERE name = 'beginnings'));

INSERT INTO article_tags (article_id, tag_id) VALUES (
    (SELECT id FROM articles WHERE slug = 'the-year-i-said-yes-to-everything'),
    (SELECT id FROM tags WHERE name = 'reflection'));
INSERT INTO article_tags (article_id, tag_id) VALUES (
    (SELECT id FROM articles WHERE slug = 'the-year-i-said-yes-to-everything'),
    (SELECT id FROM tags WHERE name = 'gratitude'));

INSERT INTO article_tags (article_id, tag_id) VALUES (
    (SELECT id FROM articles WHERE slug = 'what-shipping-my-first-app-taught-me-about-fear'),
    (SELECT id FROM tags WHERE name = 'beginnings'));
INSERT INTO article_tags (article_id, tag_id) VALUES (
    (SELECT id FROM articles WHERE slug = 'what-shipping-my-first-app-taught-me-about-fear'),
    (SELECT id FROM tags WHERE name = 'reflection'));

INSERT INTO article_tags (article_id, tag_id) VALUES (
    (SELECT id FROM articles WHERE slug = 'marrakech-at-midnight-notes-from-a-rooftop'),
    (SELECT id FROM tags WHERE name = 'travel-diary'));
INSERT INTO article_tags (article_id, tag_id) VALUES (
    (SELECT id FROM articles WHERE slug = 'marrakech-at-midnight-notes-from-a-rooftop'),
    (SELECT id FROM tags WHERE name = 'poetry'));

INSERT INTO article_tags (article_id, tag_id) VALUES (
    (SELECT id FROM articles WHERE slug = 'the-souk-taught-me-to-negotiate-with-life'),
    (SELECT id FROM tags WHERE name = 'reflection'));
INSERT INTO article_tags (article_id, tag_id) VALUES (
    (SELECT id FROM articles WHERE slug = 'the-souk-taught-me-to-negotiate-with-life'),
    (SELECT id FROM tags WHERE name = 'humor'));

-- ============ LIKES (cross-engagement between the seeded authors) ============

INSERT INTO likes (user_id, article_id, created_at) VALUES (
    (SELECT id FROM users WHERE username = 'salma_idrissi'),
    (SELECT id FROM articles WHERE slug = 'the-night-chefchaouen-turned-blue-for-me'), TIMESTAMP '2026-08-05 12:00:00');
INSERT INTO likes (user_id, article_id, created_at) VALUES (
    (SELECT id FROM users WHERE username = 'karim_alaoui'),
    (SELECT id FROM articles WHERE slug = 'the-night-chefchaouen-turned-blue-for-me'), TIMESTAMP '2026-08-05 15:00:00');
INSERT INTO likes (user_id, article_id, created_at) VALUES (
    (SELECT id FROM users WHERE username = 'nadia_tazi'),
    (SELECT id FROM articles WHERE slug = 'the-night-chefchaouen-turned-blue-for-me'), TIMESTAMP '2026-08-06 09:00:00');

INSERT INTO likes (user_id, article_id, created_at) VALUES (
    (SELECT id FROM users WHERE username = 'youssef_chraibi'),
    (SELECT id FROM articles WHERE slug = 'my-first-line-of-code-broke-production'), TIMESTAMP '2026-08-07 16:00:00');
INSERT INTO likes (user_id, article_id, created_at) VALUES (
    (SELECT id FROM users WHERE username = 'hamza_ouahbi'),
    (SELECT id FROM articles WHERE slug = 'my-first-line-of-code-broke-production'), TIMESTAMP '2026-08-08 10:00:00');
INSERT INTO likes (user_id, article_id, created_at) VALUES (
    (SELECT id FROM users WHERE username = 'amine_fassi'),
    (SELECT id FROM articles WHERE slug = 'my-first-line-of-code-broke-production'), TIMESTAMP '2026-08-08 20:00:00');

INSERT INTO likes (user_id, article_id, created_at) VALUES (
    (SELECT id FROM users WHERE username = 'nadia_tazi'),
    (SELECT id FROM articles WHERE slug = 'solo-in-lisbon-what-nobody-tells-you'), TIMESTAMP '2026-08-09 13:00:00');
INSERT INTO likes (user_id, article_id, created_at) VALUES (
    (SELECT id FROM users WHERE username = 'sara_berrada'),
    (SELECT id FROM articles WHERE slug = 'solo-in-lisbon-what-nobody-tells-you'), TIMESTAMP '2026-08-09 19:00:00');
INSERT INTO likes (user_id, article_id, created_at) VALUES (
    (SELECT id FROM users WHERE username = 'yasmine_elamrani'),
    (SELECT id FROM articles WHERE slug = 'solo-in-lisbon-what-nobody-tells-you'), TIMESTAMP '2026-08-10 08:00:00');

INSERT INTO likes (user_id, article_id, created_at) VALUES (
    (SELECT id FROM users WHERE username = 'omar_benjelloun'),
    (SELECT id FROM articles WHERE slug = 'debugging-at-3am-a-love-letter-to-terrible-code'), TIMESTAMP '2026-08-12 08:00:00');
INSERT INTO likes (user_id, article_id, created_at) VALUES (
    (SELECT id FROM users WHERE username = 'hamza_ouahbi'),
    (SELECT id FROM articles WHERE slug = 'debugging-at-3am-a-love-letter-to-terrible-code'), TIMESTAMP '2026-08-12 09:00:00');
INSERT INTO likes (user_id, article_id, created_at) VALUES (
    (SELECT id FROM users WHERE username = 'amine_fassi'),
    (SELECT id FROM articles WHERE slug = 'debugging-at-3am-a-love-letter-to-terrible-code'), TIMESTAMP '2026-08-12 21:00:00');

INSERT INTO likes (user_id, article_id, created_at) VALUES (
    (SELECT id FROM users WHERE username = 'yasmine_elamrani'),
    (SELECT id FROM articles WHERE slug = 'the-wedding-that-reminded-me-why-i-write'), TIMESTAMP '2026-08-14 07:00:00');
INSERT INTO likes (user_id, article_id, created_at) VALUES (
    (SELECT id FROM users WHERE username = 'nadia_tazi'),
    (SELECT id FROM articles WHERE slug = 'the-wedding-that-reminded-me-why-i-write'), TIMESTAMP '2026-08-14 12:00:00');
INSERT INTO likes (user_id, article_id, created_at) VALUES (
    (SELECT id FROM users WHERE username = 'sara_berrada'),
    (SELECT id FROM articles WHERE slug = 'the-wedding-that-reminded-me-why-i-write'), TIMESTAMP '2026-08-14 22:00:00');

INSERT INTO likes (user_id, article_id, created_at) VALUES (
    (SELECT id FROM users WHERE username = 'fz_bennani'),
    (SELECT id FROM articles WHERE slug = 'four-chords-and-a-broken-guitar-string'), TIMESTAMP '2026-08-16 07:00:00');
INSERT INTO likes (user_id, article_id, created_at) VALUES (
    (SELECT id FROM users WHERE username = 'hamza_ouahbi'),
    (SELECT id FROM articles WHERE slug = 'four-chords-and-a-broken-guitar-string'), TIMESTAMP '2026-08-16 11:00:00');
INSERT INTO likes (user_id, article_id, created_at) VALUES (
    (SELECT id FROM users WHERE username = 'salma_idrissi'),
    (SELECT id FROM articles WHERE slug = 'four-chords-and-a-broken-guitar-string'), TIMESTAMP '2026-08-16 21:00:00');

INSERT INTO likes (user_id, article_id, created_at) VALUES (
    (SELECT id FROM users WHERE username = 'sara_berrada'),
    (SELECT id FROM articles WHERE slug = 'the-year-i-said-yes-to-everything'), TIMESTAMP '2026-08-17 10:00:00');
INSERT INTO likes (user_id, article_id, created_at) VALUES (
    (SELECT id FROM users WHERE username = 'omar_benjelloun'),
    (SELECT id FROM articles WHERE slug = 'the-year-i-said-yes-to-everything'), TIMESTAMP '2026-08-17 14:00:00');
INSERT INTO likes (user_id, article_id, created_at) VALUES (
    (SELECT id FROM users WHERE username = 'karim_alaoui'),
    (SELECT id FROM articles WHERE slug = 'the-year-i-said-yes-to-everything'), TIMESTAMP '2026-08-18 09:00:00');

INSERT INTO likes (user_id, article_id, created_at) VALUES (
    (SELECT id FROM users WHERE username = 'youssef_chraibi'),
    (SELECT id FROM articles WHERE slug = 'what-shipping-my-first-app-taught-me-about-fear'), TIMESTAMP '2026-08-19 18:00:00');
INSERT INTO likes (user_id, article_id, created_at) VALUES (
    (SELECT id FROM users WHERE username = 'karim_alaoui'),
    (SELECT id FROM articles WHERE slug = 'what-shipping-my-first-app-taught-me-about-fear'), TIMESTAMP '2026-08-20 08:00:00');
INSERT INTO likes (user_id, article_id, created_at) VALUES (
    (SELECT id FROM users WHERE username = 'omar_benjelloun'),
    (SELECT id FROM articles WHERE slug = 'what-shipping-my-first-app-taught-me-about-fear'), TIMESTAMP '2026-08-20 20:00:00');

INSERT INTO likes (user_id, article_id, created_at) VALUES (
    (SELECT id FROM users WHERE username = 'amine_fassi'),
    (SELECT id FROM articles WHERE slug = 'marrakech-at-midnight-notes-from-a-rooftop'), TIMESTAMP '2026-08-22 09:00:00');
INSERT INTO likes (user_id, article_id, created_at) VALUES (
    (SELECT id FROM users WHERE username = 'yasmine_elamrani'),
    (SELECT id FROM articles WHERE slug = 'marrakech-at-midnight-notes-from-a-rooftop'), TIMESTAMP '2026-08-22 13:00:00');
INSERT INTO likes (user_id, article_id, created_at) VALUES (
    (SELECT id FROM users WHERE username = 'fz_bennani'),
    (SELECT id FROM articles WHERE slug = 'marrakech-at-midnight-notes-from-a-rooftop'), TIMESTAMP '2026-08-23 07:00:00');

INSERT INTO likes (user_id, article_id, created_at) VALUES (
    (SELECT id FROM users WHERE username = 'salma_idrissi'),
    (SELECT id FROM articles WHERE slug = 'the-souk-taught-me-to-negotiate-with-life'), TIMESTAMP '2026-08-23 15:00:00');
INSERT INTO likes (user_id, article_id, created_at) VALUES (
    (SELECT id FROM users WHERE username = 'fz_bennani'),
    (SELECT id FROM articles WHERE slug = 'the-souk-taught-me-to-negotiate-with-life'), TIMESTAMP '2026-08-23 21:00:00');
INSERT INTO likes (user_id, article_id, created_at) VALUES (
    (SELECT id FROM users WHERE username = 'nadia_tazi'),
    (SELECT id FROM articles WHERE slug = 'the-souk-taught-me-to-negotiate-with-life'), TIMESTAMP '2026-08-24 08:00:00');

-- ============ COMMENTS ============

INSERT INTO comments (content, created_at, article_id, user_id) VALUES (
    'This made me want to book a flight to Chefchaouen right now. Beautifully written.',
    TIMESTAMP '2026-08-05 13:00:00',
    (SELECT id FROM articles WHERE slug = 'the-night-chefchaouen-turned-blue-for-me'),
    (SELECT id FROM users WHERE username = 'salma_idrissi'));
INSERT INTO comments (content, created_at, article_id, user_id) VALUES (
    'The tea-with-a-stranger detail got me. What a lovely night.',
    TIMESTAMP '2026-08-06 10:00:00',
    (SELECT id FROM articles WHERE slug = 'the-night-chefchaouen-turned-blue-for-me'),
    (SELECT id FROM users WHERE username = 'karim_alaoui'));

INSERT INTO comments (content, created_at, article_id, user_id) VALUES (
    'I felt this in my soul. We have all been there staring at a red terminal at 2am.',
    TIMESTAMP '2026-08-07 17:00:00',
    (SELECT id FROM articles WHERE slug = 'my-first-line-of-code-broke-production'),
    (SELECT id FROM users WHERE username = 'youssef_chraibi'));
INSERT INTO comments (content, created_at, article_id, user_id) VALUES (
    'The rubber duck line killed me. Also, forever scared of Fridays now.',
    TIMESTAMP '2026-08-08 11:00:00',
    (SELECT id FROM articles WHERE slug = 'my-first-line-of-code-broke-production'),
    (SELECT id FROM users WHERE username = 'hamza_ouahbi'));

INSERT INTO comments (content, created_at, article_id, user_id) VALUES (
    'Booking a solo trip immediately after reading this. Thank you for the courage.',
    TIMESTAMP '2026-08-09 14:00:00',
    (SELECT id FROM articles WHERE slug = 'solo-in-lisbon-what-nobody-tells-you'),
    (SELECT id FROM users WHERE username = 'nadia_tazi'));
INSERT INTO comments (content, created_at, article_id, user_id) VALUES (
    'Alfama at golden hour sounds like a dream. Loved this.',
    TIMESTAMP '2026-08-10 09:00:00',
    (SELECT id FROM articles WHERE slug = 'solo-in-lisbon-what-nobody-tells-you'),
    (SELECT id FROM users WHERE username = 'sara_berrada'));

INSERT INTO comments (content, created_at, article_id, user_id) VALUES (
    'The missing semicolon plot twist is too real.',
    TIMESTAMP '2026-08-12 08:30:00',
    (SELECT id FROM articles WHERE slug = 'debugging-at-3am-a-love-letter-to-terrible-code'),
    (SELECT id FROM users WHERE username = 'omar_benjelloun'));
INSERT INTO comments (content, created_at, article_id, user_id) VALUES (
    'This is exactly why I stay away from backend code. Respect.',
    TIMESTAMP '2026-08-13 09:00:00',
    (SELECT id FROM articles WHERE slug = 'debugging-at-3am-a-love-letter-to-terrible-code'),
    (SELECT id FROM users WHERE username = 'amine_fassi'));

INSERT INTO comments (content, created_at, article_id, user_id) VALUES (
    'Your grandmother dancing sounds like the best kind of joy. Beautiful essay.',
    TIMESTAMP '2026-08-14 08:00:00',
    (SELECT id FROM articles WHERE slug = 'the-wedding-that-reminded-me-why-i-write'),
    (SELECT id FROM users WHERE username = 'yasmine_elamrani'));
INSERT INTO comments (content, created_at, article_id, user_id) VALUES (
    'This made me miss my own family gatherings so much.',
    TIMESTAMP '2026-08-14 20:00:00',
    (SELECT id FROM articles WHERE slug = 'the-wedding-that-reminded-me-why-i-write'),
    (SELECT id FROM users WHERE username = 'nadia_tazi'));

INSERT INTO comments (content, created_at, article_id, user_id) VALUES (
    'The broken string turning into an a cappella moment gave me chills.',
    TIMESTAMP '2026-08-16 08:00:00',
    (SELECT id FROM articles WHERE slug = 'four-chords-and-a-broken-guitar-string'),
    (SELECT id FROM users WHERE username = 'fz_bennani'));
INSERT INTO comments (content, created_at, article_id, user_id) VALUES (
    'Confidence earned the hard way. Love this.',
    TIMESTAMP '2026-08-17 07:00:00',
    (SELECT id FROM articles WHERE slug = 'four-chords-and-a-broken-guitar-string'),
    (SELECT id FROM users WHERE username = 'hamza_ouahbi'));

INSERT INTO comments (content, created_at, article_id, user_id) VALUES (
    'Needed to read this today, thank you.',
    TIMESTAMP '2026-08-17 11:00:00',
    (SELECT id FROM articles WHERE slug = 'the-year-i-said-yes-to-everything'),
    (SELECT id FROM users WHERE username = 'sara_berrada'));
INSERT INTO comments (content, created_at, article_id, user_id) VALUES (
    'The line about boundaries hit hard.',
    TIMESTAMP '2026-08-18 10:00:00',
    (SELECT id FROM articles WHERE slug = 'the-year-i-said-yes-to-everything'),
    (SELECT id FROM users WHERE username = 'omar_benjelloun'));

INSERT INTO comments (content, created_at, article_id, user_id) VALUES (
    'The anticlimactic silence after launch is SO real. Congrats again on shipping.',
    TIMESTAMP '2026-08-19 19:00:00',
    (SELECT id FROM articles WHERE slug = 'what-shipping-my-first-app-taught-me-about-fear'),
    (SELECT id FROM users WHERE username = 'youssef_chraibi'));
INSERT INTO comments (content, created_at, article_id, user_id) VALUES (
    'This is basically my open mic story but for code.',
    TIMESTAMP '2026-08-20 21:00:00',
    (SELECT id FROM articles WHERE slug = 'what-shipping-my-first-app-taught-me-about-fear'),
    (SELECT id FROM users WHERE username = 'karim_alaoui'));

INSERT INTO comments (content, created_at, article_id, user_id) VALUES (
    'I could hear Jemaa el-Fna just from reading this.',
    TIMESTAMP '2026-08-22 10:00:00',
    (SELECT id FROM articles WHERE slug = 'marrakech-at-midnight-notes-from-a-rooftop'),
    (SELECT id FROM users WHERE username = 'amine_fassi'));
INSERT INTO comments (content, created_at, article_id, user_id) VALUES (
    'Gorgeous writing, felt like I was there.',
    TIMESTAMP '2026-08-23 08:00:00',
    (SELECT id FROM articles WHERE slug = 'marrakech-at-midnight-notes-from-a-rooftop'),
    (SELECT id FROM users WHERE username = 'yasmine_elamrani'));

INSERT INTO comments (content, created_at, article_id, user_id) VALUES (
    'The vendor''s lesson about patience is staying with me.',
    TIMESTAMP '2026-08-23 16:00:00',
    (SELECT id FROM articles WHERE slug = 'the-souk-taught-me-to-negotiate-with-life'),
    (SELECT id FROM users WHERE username = 'salma_idrissi'));
INSERT INTO comments (content, created_at, article_id, user_id) VALUES (
    'This made me laugh and then quietly reflect. Great piece.',
    TIMESTAMP '2026-08-24 09:00:00',
    (SELECT id FROM articles WHERE slug = 'the-souk-taught-me-to-negotiate-with-life'),
    (SELECT id FROM users WHERE username = 'fz_bennani'));
