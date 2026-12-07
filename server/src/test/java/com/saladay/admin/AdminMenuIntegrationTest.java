package com.saladay.admin;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

class AdminMenuIntegrationTest extends AdminTestSupport {

    private static final Path STORAGE = Path.of("build/test-uploads");

    private String uniqueName(String base) {
        return base + "-" + UUID.randomUUID().toString().substring(0, 6);
    }

    private long menuIdFrom(String redirectUrl) {
        assertThat(redirectUrl).matches("/admin/menus/\\d+");
        return Long.parseLong(redirectUrl.substring("/admin/menus/".length()));
    }

    private String imagePathOf(long menuId) {
        return jdbc.sql("SELECT image_path FROM menus WHERE id = :id").param("id", menuId)
                .query(String.class).optional().orElse(null);
    }

    @Test
    void adminPagesRender() {
        long menu = createMenu("화면 확인", 8_000, 3);
        for (String uri : new String[]{"/admin", "/admin/orders", "/admin/menus", "/admin/menus/new",
                "/admin/menus/" + menu, "/admin/stock", "/admin/categories"}) {
            var result = adminGet(uri);
            assertThat(result.getResponse().getStatus()).as(uri + "\n" + body(result)).isEqualTo(200);
            assertThat(body(result)).as(uri).contains("샐러데이").contains("로그아웃");
        }
    }

    @Test
    void menuCreateUpdateAndDelete() {
        long category = testCategoryId();
        String name = uniqueName("관리 샐러드");

        String location = redirect(adminMultipart("/admin/menus", null,
                "categoryId", String.valueOf(category), "name", name, "description", "신선한 채소",
                "price", "9900", "sortOrder", "3", "active", "true", "stockQuantity", "12", "thresholdAlert", "2"));
        long menuId = menuIdFrom(location);

        assertThat(jdbc.sql("SELECT name || '/' || price || '/' || active || '/' || description FROM menus WHERE id = :id")
                .param("id", menuId).query(String.class).single()).isEqualTo(name + "/9900/true/신선한 채소");
        assertThat(stockOf(menuId)).isEqualTo(12);
        assertThat(body(get("/api/menus"))).contains(name);

        // update: new price, hidden from the kiosk ("active" unchecked -> only the marker is sent)
        redirect(adminMultipart("/admin/menus/" + menuId, null,
                "categoryId", String.valueOf(category), "name", name + " 수정", "description", "",
                "price", "10500", "sortOrder", "1", "_active", "on"));
        assertThat(jdbc.sql("SELECT name || '/' || price || '/' || active FROM menus WHERE id = :id")
                .param("id", menuId).query(String.class).single()).isEqualTo(name + " 수정/10500/false");
        assertThat(jdbc.sql("SELECT description FROM menus WHERE id = :id").param("id", menuId)
                .query(String.class).optional()).isEmpty();
        assertThat(stockOf(menuId)).as("stock is not changed by the menu form").isEqualTo(12);

        // delete
        assertThat(redirect(adminPost("/admin/menus/" + menuId + "/delete"))).isEqualTo("/admin/menus");
        assertThat(jdbc.sql("SELECT count(*) FROM menus WHERE id = :id").param("id", menuId)
                .query(Integer.class).single()).isZero();
        assertThat(jdbc.sql("SELECT count(*) FROM menu_inventories WHERE menu_id = :id").param("id", menuId)
                .query(Integer.class).single()).isZero();
    }

    @Test
    void invalidMenuFormIsShownAgainWithErrors() {
        int before = jdbc.sql("SELECT count(*) FROM menus").query(Integer.class).single();

        var result = adminMultipart("/admin/menus", null, "categoryId", String.valueOf(testCategoryId()),
                "name", " ", "price", "-5");

        assertThat(result.getResponse().getStatus()).isEqualTo(200);
        assertThat(body(result)).contains("메뉴 이름을 입력해 주세요.").contains("가격은 0원 이상이어야 합니다.");
        assertThat(jdbc.sql("SELECT count(*) FROM menus").query(Integer.class).single()).isEqualTo(before);
    }

    @Test
    void optionAddUpdateAndDelete() {
        long menuId = createMenu("옵션 관리", 7_000, 5);

        redirect(adminPost("/admin/menus/" + menuId + "/options", "name", "닭가슴살", "type", "TOPPING",
                "extraPrice", "2000", "maxQuantity", "3", "displayOrder", "1", "active", "true", "_required", "on"));
        long optionId = jdbc.sql("SELECT id FROM menu_options WHERE menu_id = :m").param("m", menuId)
                .query(Long.class).single();

        redirect(adminPost("/admin/menus/" + menuId + "/options/" + optionId, "name", "닭가슴살 듬뿍",
                "type", "TOPPING", "extraPrice", "2500", "maxQuantity", "2", "displayOrder", "0",
                "required", "true", "_required", "on", "_defaultSelected", "on", "active", "true", "_active", "on"));
        assertThat(jdbc.sql("""
                        SELECT name || '/' || extra_price || '/' || max_quantity || '/' || required || '/' || active
                        FROM menu_options WHERE id = :id""")
                .param("id", optionId).query(String.class).single()).isEqualTo("닭가슴살 듬뿍/2500/2/true/true");

        // an option of another menu cannot be changed through this menu
        long otherMenu = createMenu("다른 메뉴", 5_000, 1);
        var wrong = adminPost("/admin/menus/" + otherMenu + "/options/" + optionId + "/delete");
        assertThat(flash(wrong, "error")).isEqualTo("옵션을 찾을 수 없습니다.");

        redirect(adminPost("/admin/menus/" + menuId + "/options/" + optionId + "/delete"));
        assertThat(jdbc.sql("SELECT count(*) FROM menu_options WHERE id = :id").param("id", optionId)
                .query(Integer.class).single()).isZero();
    }

    @Test
    void stockUpdateAndManualSoldOut() {
        long menuId = createMenu("재고 관리", 6_000, 2);

        redirect(adminPost("/admin/stock/" + menuId, "stockQuantity", "40", "thresholdAlert", "4",
                "soldOut", "true", "_soldOut", "on"));
        assertThat(jdbc.sql("""
                        SELECT stock_quantity || '/' || threshold_alert || '/' || sold_out_manually
                        FROM menu_inventories WHERE menu_id = :m""")
                .param("m", menuId).query(String.class).single()).isEqualTo("40/4/true");

        redirect(adminPost("/admin/stock/" + menuId, "stockQuantity", "-1", "thresholdAlert", "0"));
        assertThat(stockOf(menuId)).as("negative stock is rejected").isEqualTo(40);
    }

    @Test
    void categoryCreateRenameAndDelete() {
        String name = uniqueName("시즌");
        redirect(adminPost("/admin/categories", "name", name, "sortOrder", "50", "active", "true"));
        long id = jdbc.sql("SELECT id FROM categories WHERE name = :n").param("n", name).query(Long.class).single();

        var duplicate = adminPost("/admin/categories", "name", name, "sortOrder", "1");
        assertThat(flash(duplicate, "error")).isEqualTo("같은 이름의 카테고리가 이미 있습니다.");

        redirect(adminPost("/admin/categories/" + id, "name", name + "2", "sortOrder", "7", "_active", "on"));
        assertThat(jdbc.sql("SELECT name || '/' || sort_order || '/' || active FROM categories WHERE id = :id")
                .param("id", id).query(String.class).single()).isEqualTo(name + "2/7/false");

        var inUse = adminPost("/admin/categories/" + testCategoryId() + "/delete");
        assertThat(flash(inUse, "error")).isEqualTo("메뉴가 남아 있는 카테고리는 삭제할 수 없습니다.");

        redirect(adminPost("/admin/categories/" + id + "/delete"));
        assertThat(jdbc.sql("SELECT count(*) FROM categories WHERE id = :id").param("id", id)
                .query(Integer.class).single()).isZero();
    }

    @Test
    void imageUploadIsStoredOnDiskAndServedUnderFiles() throws Exception {
        long category = testCategoryId();
        var image = new MockMultipartFile("image", "../../evil name.png", "image/png", PNG);

        long menuId = menuIdFrom(redirect(adminMultipart("/admin/menus", image, "categoryId",
                String.valueOf(category), "name", uniqueName("이미지 메뉴"), "price", "5000", "active", "true")));

        String path = imagePathOf(menuId);
        assertThat(path).matches("menus/[0-9a-f-]{36}\\.png");
        assertThat(Files.readAllBytes(STORAGE.resolve(path))).isEqualTo(PNG);
        var served = get("/files/" + path);
        assertThat(served.getResponse().getStatus()).isEqualTo(200);
        assertThat(served.getResponse().getContentAsByteArray()).isEqualTo(PNG);
        assertThat(body(get("/api/menus"))).contains("/files/" + path);

        // replacing the image removes the old file
        byte[] jpeg = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 0x10, 'J', 'F', 'I', 'F', 0, 1};
        redirect(adminMultipart("/admin/menus/" + menuId, new MockMultipartFile("image", "b.jpg", "image/jpeg", jpeg),
                "categoryId", String.valueOf(category), "name", "이미지 교체", "price", "5000", "active", "true"));
        String newPath = imagePathOf(menuId);
        assertThat(newPath).endsWith(".jpg").isNotEqualTo(path);
        assertThat(Files.exists(STORAGE.resolve(newPath))).isTrue();
        assertThat(Files.exists(STORAGE.resolve(path))).isFalse();

        // remove image
        redirect(adminMultipart("/admin/menus/" + menuId, null, "categoryId", String.valueOf(category),
                "name", "이미지 교체", "price", "5000", "active", "true", "removeImage", "true"));
        assertThat(imagePathOf(menuId)).isNull();
        assertThat(Files.exists(STORAGE.resolve(newPath))).isFalse();
    }

    @Test
    void nonImageUploadIsRejectedAndNothingIsSaved() {
        int before = jdbc.sql("SELECT count(*) FROM menus").query(Integer.class).single();
        var fake = new MockMultipartFile("image", "photo.png", "image/png", "<script>alert(1)</script>".getBytes());

        var result = adminMultipart("/admin/menus", fake, "categoryId", String.valueOf(testCategoryId()),
                "name", uniqueName("가짜 이미지"), "price", "5000");

        assertThat(result.getResponse().getStatus()).isEqualTo(302);
        assertThat(flash(result, "error")).isEqualTo("JPG, PNG, WEBP, GIF 이미지(5MB 이하)만 올릴 수 있습니다.");
        assertThat(jdbc.sql("SELECT count(*) FROM menus").query(Integer.class).single()).isEqualTo(before);
    }
}
