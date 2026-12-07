# 메뉴 이미지 생성 프롬프트

현재 DB의 메뉴 13개는 이미지 경로만 있고 실제 파일이 없어서 전부 기본 이미지(`front/public/img/placeholder.png`)로 보입니다. 아래 프롬프트로 다른 이미지 생성 AI에 맡기고, 결과 파일을 지정한 파일명으로 저장하면 됩니다.

## 저장 위치와 규격

- 저장: `server/uploads/menus/<파일명>` (서버 `STORAGE_ROOT` 기본값 `./uploads`, 화면에서는 `/files/menus/<파일명>`으로 보임)
- 파일명은 아래 표 그대로. DB `menus.image_path`가 `menus/<파일명>`을 가리킵니다.
- 형식: JPG, **4:3 가로** (권장 1200×900). 메뉴 카드가 가로로 넓게 잘라 쓰므로 음식은 가운데에 두고 가장자리는 여백으로.
- 용량: 장당 300KB 안팎이면 충분 (키오스크 로딩용)

## 공통 스타일 (모든 프롬프트 앞에 붙이기)

> Professional food photography for a salad-shop kiosk menu. 4:3 landscape, subject centered with generous margin on all sides. Soft natural daylight from the upper left, gentle shadows. Clean light background: pale warm-white table surface, minimal props. Shot from a 45-degree angle, shallow depth of field, crisp focus on the food. Fresh, bright, appetizing, consistent look across a menu series. No text, no logos, no brand names, no watermarks, no people, no hands.

샐러드는 같은 **무광 흰색 둥근 볼**, 음료는 같은 **투명 유리잔 또는 무지 병**으로 통일하면 메뉴판이 한 세트처럼 보입니다.

## 기존 메뉴 (DB 시드 13개)

| 파일명 | 메뉴 | 프롬프트 (공통 스타일 뒤에) |
| --- | --- | --- |
| `bulgogi_salad.jpg` | 불고기 샐러드 | A matte white round bowl of salad: Korean char-grilled bulgogi beef slices with sesame seeds on top of mixed greens, cherry tomatoes, cucumber, shredded carrot and a scoop of brown rice on the side. |
| `chicken_caesar_salad.jpg` | 치킨 시저 샐러드 | A matte white round bowl of chicken Caesar salad: sliced grilled chicken breast, crisp romaine, croutons, shaved parmesan, creamy Caesar dressing drizzled on top. |
| `salmon_salad.jpg` | 연어 샐러드 | A matte white round bowl of salad with folded smoked salmon slices over mixed baby greens, red onion, capers, cherry tomatoes and a lemon wedge. |
| `chickpea_salad.jpg` | 병아리콩 샐러드 | A matte white round bowl of vegan salad: roasted chickpeas, mixed greens, cucumber, red bell pepper, purple cabbage, avocado slices, light lemon-tahini drizzle. |
| `bacon_egg_salad.jpg` | 베이컨 에그 샐러드 | A matte white round bowl of salad: crispy bacon pieces, a soft-boiled egg cut in half with a jammy yolk, romaine lettuce, cherry tomatoes. |
| `baked_potato.jpg` | 통감자 구이 | A whole baked potato, air-fried golden skin, split open with steam, a small pat of butter and a pinch of parsley, on a small white plate. |
| `sweet_pumpkin.jpg` | 미니 단호박구이 | Roasted wedges of Korean mini kabocha squash with green skin and bright orange flesh, lightly caramelized, on a small white plate. |
| `grain_bread.jpg` | 곡물빵 (1개) | A single rustic multigrain bread roll with seeds on the crust, one slice cut to show the dense grainy crumb, on a small wooden board. |
| `cola.jpg` | 콜라 | A tall clear glass of cola with ice cubes and bubbles, condensation on the glass, next to a plain unlabeled glass bottle. No brand. |
| `cider.jpg` | 사이다 | A tall clear glass of clear lemon-lime soda with ice cubes and fizzing bubbles, a thin lime slice, next to a plain unlabeled green glass bottle. No brand. |
| `peach_iced_tea.jpg` | 아이스티 (복숭아) | A tall clear glass of peach iced tea, amber color, ice cubes, a fresh peach slice on the rim, a few peach slices beside it. |
| `water.jpg` | 생수 | A plain unlabeled clear plastic water bottle, 500ml, with cold condensation droplets, next to a clear glass of water. No brand. |
| `bottled_beer.jpg` | 병맥주 (330ml) | A 330ml unlabeled brown glass beer bottle and a clear glass of golden lager with a foamy head, condensation droplets. No brand, no people. |

## 추가 메뉴 제안 (6개)

카테고리마다 선택지가 조금씩 늘도록 샐러드 3, 사이드 1, 음료 1, 주류 1을 골랐습니다. 가격은 기존 메뉴 가격대에 맞췄습니다. DB 추가는 별도 작업입니다 (아래 참고).

| 카테고리 | 메뉴 | 설명 | 가격 | 파일명 | 프롬프트 (공통 스타일 뒤에) |
| --- | --- | --- | --- | --- | --- |
| 샐러드 | 쉬림프 아보카도 샐러드 | 구운 새우 + 아보카도 | 8,500 | `shrimp_avocado_salad.jpg` | A matte white round bowl of salad: grilled shrimp with light char marks, sliced avocado fan, mixed greens, cherry tomatoes, corn kernels, lime wedge. |
| 샐러드 | 리코타 치즈 샐러드 | 리코타 + 견과류 + 발사믹 | 7,200 | `ricotta_salad.jpg` | A matte white round bowl of salad: scoops of fresh white ricotta cheese, arugula and baby greens, walnuts, cranberries, cherry tomatoes, balsamic glaze drizzle. |
| 샐러드 | 두부 포케 | 비건 + 현미 + 구운 두부 | 7,300 | `tofu_poke.jpg` | A matte white round bowl of vegan poke: golden pan-seared tofu cubes, brown rice, edamame, shredded purple cabbage, carrot, cucumber, seaweed salad, sesame seeds. |
| 사이드 | 그릭요거트 컵 | 그래놀라 + 블루베리 | 2,800 | `greek_yogurt.jpg` | A small clear glass cup of thick white Greek yogurt topped with crunchy granola, fresh blueberries and a drizzle of honey. |
| 음료 | 착즙 오렌지 주스 | 100% 착즙 | 2,500 | `orange_juice.jpg` | A tall clear glass of fresh-squeezed orange juice with visible pulp, a halved orange beside it, no ice. |
| 주류 | 하이볼 | 위스키 + 탄산수 + 레몬 | 4,500 | `highball.jpg` | A tall clear highball glass with whisky soda, clear ice, lemon peel twist, fine bubbles, condensation. No brand, no bottle label, no people. |

## 생성 후 할 일

1. 결과물을 위 파일명으로 `server/uploads/menus/`에 넣기 (기존 13개는 그것만으로 화면에 바로 반영)
2. 추가 메뉴 6개는 DB에 메뉴 행이 있어야 보입니다. 관리자 화면(3단계)에서 등록하거나, Flyway 마이그레이션으로 시드를 추가합니다. 관리자 세션이 V4 마이그레이션을 쓰고 있을 수 있으니 번호 충돌에 주의하세요. 재고(`menu_inventories`) 행과, 샐러드라면 사이즈 같은 필수 옵션 행도 기존 메뉴와 같은 방식으로 함께 넣어야 합니다.
3. 메뉴 카드 크기에서 음식이 잘리지 않는지 키오스크 화면에서 한 번 확인
