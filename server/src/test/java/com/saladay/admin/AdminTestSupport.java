package com.saladay.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;

import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.assertj.MockMvcTester.MockMvcRequestBuilder;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import com.saladay.support.KioskApiTestSupport;

/** Back office helpers: requests as a logged-in admin with a CSRF token, paid orders. */
public abstract class AdminTestSupport extends KioskApiTestSupport {

    protected static final RequestPostProcessor ADMIN = user("tester").roles("ADMIN");

    /** Smallest valid PNG header (enough for the magic byte check). */
    protected static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0x0D,
            'I', 'H', 'D', 'R'};

    protected MvcTestResult adminGet(String uri) {
        return mvc.get().uri(uri).with(ADMIN).exchange();
    }

    /** Form POST; {@code params} are name/value pairs. */
    protected MvcTestResult adminPost(String uri, String... params) {
        MockMvcRequestBuilder request = mvc.post().uri(uri).with(ADMIN).with(csrf());
        for (int i = 0; i < params.length; i += 2) {
            request = request.param(params[i], params[i + 1]);
        }
        return request.exchange();
    }

    /** Multipart form POST with an optional {@code image} file. */
    protected MvcTestResult adminMultipart(String uri, MockMultipartFile image, String... params) {
        var request = mvc.post().uri(uri).with(ADMIN).with(csrf()).multipart();
        if (image != null) {
            request = request.file(image);
        }
        for (int i = 0; i < params.length; i += 2) {
            request = request.param(params[i], params[i + 1]);
        }
        return request.exchange();
    }

    protected static String redirect(MvcTestResult result) {
        assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(302);
        return result.getResponse().getRedirectedUrl();
    }

    protected static Object flash(MvcTestResult result, String name) {
        return result.getMvcResult().getFlashMap().get(name);
    }

    /** Kiosk order paid through the (stubbed) Toss confirm. */
    protected String paidOrder(Long memberId, int points, String itemsJson) {
        String order = createOrder(memberId, points, itemsJson);
        int payable = payableOf(order);
        if (payable > 0) {
            var result = post("/api/payments/toss/confirm", "{\"paymentKey\":\"pk_" + order + "\",\"orderId\":\""
                    + order + "\",\"amount\":" + payable + "}");
            assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(200);
        }
        assertThat(statusOf(order)).isEqualTo("PAID");
        return order;
    }

    protected long orderId(String orderNumber) {
        return jdbc.sql("SELECT id FROM orders WHERE order_number = :n").param("n", orderNumber)
                .query(Long.class).single();
    }

    protected int payableOf(String orderNumber) {
        return jdbc.sql("SELECT payable_amount FROM orders WHERE order_number = :n").param("n", orderNumber)
                .query(Integer.class).single();
    }
}
