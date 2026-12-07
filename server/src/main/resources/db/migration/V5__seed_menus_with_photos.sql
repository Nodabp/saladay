-- Menus whose photos already ship in uploads/menus but were missing from the V2 seed.
-- Category ids are looked up by name and sort_order continues after the category's last menu,
-- so this also applies cleanly to databases where menus were added through the admin.

INSERT INTO menus (category_id, name, description, price, image_path, sort_order)
SELECT c.id, v.name, v.description, v.price, v.image_path,
       COALESCE((SELECT max(m.sort_order) FROM menus m WHERE m.category_id = c.id), 0) + v.ord
FROM (VALUES
    ('샐러드', '리코타 치즈 샐러드',       '리코타 치즈 + 방울토마토 + 발사믹', 7200, 'menus/ricotta_salad.jpg',        1),
    ('샐러드', '쉬림프 아보카도 샐러드',   '구운 새우 + 아보카도 + 레몬드레싱', 8500, 'menus/shrimp_avocado_salad.jpg', 2),
    ('샐러드', '두부 포케',                '구운 두부 + 현미 + 참깨드레싱',     7800, 'menus/tofu_poke.jpg',            3),
    ('사이드', '그릭요거트',               '그래놀라 + 꿀 토핑',                3000, 'menus/greek_yogurt.jpg',         1),
    ('음료',   '오렌지 주스',              '100% 착즙',                         2500, 'menus/orange_juice.jpg',         1),
    ('주류',   '하이볼',                   '성인 인증 필요',                    5500, 'menus/highball.jpg',             1)
) AS v(category, name, description, price, image_path, ord)
JOIN categories c ON c.name = v.category
WHERE NOT EXISTS (SELECT 1 FROM menus m WHERE m.name = v.name);

INSERT INTO menu_inventories (menu_id, stock_quantity, threshold_alert)
SELECT m.id, 100, 10
FROM menus m
WHERE m.image_path IN ('menus/ricotta_salad.jpg', 'menus/shrimp_avocado_salad.jpg', 'menus/tofu_poke.jpg',
                       'menus/greek_yogurt.jpg', 'menus/orange_juice.jpg', 'menus/highball.jpg')
  AND NOT EXISTS (SELECT 1 FROM menu_inventories i WHERE i.menu_id = m.id);
