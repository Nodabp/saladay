-- Small, reproducible sample catalogue adapted from the old saladayDB.sql.
-- Explicit ids keep references stable; sequences are re-synced at the end.
-- Image columns hold paths relative to the upload root (app.storage.root).

INSERT INTO categories (id, name, description, icon_path, sort_order, adult_only) VALUES
    (1, '샐러드', '다양한 채소와 토핑으로 구성된 건강식', 'categories/salad.png', 1, false),
    (2, '사이드', '샐러드와 함께 즐기는 사이드',           'categories/side.png',  2, false),
    (3, '음료',   '탄산음료, 차, 생수',                    'categories/drink.png', 3, false),
    (4, '주류',   '성인 인증이 필요한 메뉴',               'categories/beer.png',  4, true);

INSERT INTO menus (id, category_id, name, description, price, image_path, sort_order) VALUES
    (1,  1, '불고기 샐러드',      '직화 불고기 + 야채 + 현미',  7500, 'menus/bulgogi_salad.jpg',       1),
    (2,  1, '치킨 시저 샐러드',   '닭가슴살 + 시저드레싱',      6800, 'menus/chicken_caesar_salad.jpg', 2),
    (3,  1, '연어 샐러드',        '훈제 연어 + 믹스 채소',      8200, 'menus/salmon_salad.jpg',         3),
    (4,  1, '병아리콩 샐러드',    '채식용 + 단백질 보강',       6500, 'menus/chickpea_salad.jpg',       4),
    (5,  1, '베이컨 에그 샐러드', '베이컨, 반숙란, 로메인',     7000, 'menus/bacon_egg_salad.jpg',      5),
    (6,  2, '통감자 구이',        '에어프라이드 방식',          2000, 'menus/baked_potato.jpg',         1),
    (7,  2, '미니 단호박구이',    '간단한 당류 보충',           2300, 'menus/sweet_pumpkin.jpg',        2),
    (8,  2, '곡물빵 (1개)',       '고소한 식감',                1800, 'menus/grain_bread.jpg',          3),
    (9,  3, '콜라',               '탄산음료',                   1500, 'menus/cola.jpg',                 1),
    (10, 3, '사이다',             '탄산음료',                   1500, 'menus/cider.jpg',                2),
    (11, 3, '아이스티 (복숭아)',  '달콤한 음료',                1700, 'menus/peach_iced_tea.jpg',       3),
    (12, 3, '생수',               '무가당',                     1000, 'menus/water.jpg',                4),
    (13, 4, '병맥주 (330ml)',     '성인 인증 필요',             3800, 'menus/bottled_beer.jpg',         1);

INSERT INTO menu_options (id, menu_id, name, option_type, extra_price, default_selected, required, max_quantity, display_order, image_path) VALUES
    (1, 1, '현미밥 추가',   'EXTRA',   1000, false, false, 2, 1, 'options/brown_rice.jpg'),
    (2, 2, '치즈 추가',     'TOPPING',  500, false, false, 3, 1, 'options/cheese.jpg'),
    (3, 2, '아보카도 추가', 'TOPPING', 1000, false, false, 2, 2, 'options/avocado.jpg'),
    (4, 3, '밥 추가',       'EXTRA',   1000, false, false, 2, 1, 'options/rice.jpg'),
    (5, 3, '레귤러',        'SIZE',       0, true,  true,  1, 2, NULL),
    (6, 3, '라지',          'SIZE',    1500, false, true,  1, 3, NULL),
    (7, 9, '얼음 추가',     'EXTRA',      0, false, false, 1, 1, NULL);

INSERT INTO menu_inventories (menu_id, stock_quantity, threshold_alert)
SELECT id, 100, 10 FROM menus;

SELECT setval(pg_get_serial_sequence('categories', 'id'),   (SELECT max(id) FROM categories));
SELECT setval(pg_get_serial_sequence('menus', 'id'),        (SELECT max(id) FROM menus));
SELECT setval(pg_get_serial_sequence('menu_options', 'id'), (SELECT max(id) FROM menu_options));
