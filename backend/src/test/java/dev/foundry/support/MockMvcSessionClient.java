package dev.foundry.support;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.servlet.http.Cookie;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;

public final class MockMvcSessionClient {

    private final Map<String, Cookie> cookies = new LinkedHashMap<>();
    private String csrf;

    public static MockMvcSessionClient login(MockMvc mockMvc, String username, String password) throws Exception {
        return login(mockMvc, username, password, false);
    }

    public static MockMvcSessionClient login(
            MockMvc mockMvc,
            String username,
            String password,
            boolean rememberMe
    ) throws Exception {
        MockMvcSessionClient client = new MockMvcSessionClient();
        client.fetchCsrf(mockMvc);
        MockHttpServletResponse response = mockMvc.perform(client.applyWithCsrf(post("/api/auth/login"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + password
                                + "\",\"rememberMe\":" + rememberMe + "}"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse();
        client.update(response);
        return client;
    }

    public String fetchCsrf(MockMvc mockMvc) throws Exception {
        MockHttpServletResponse response = mockMvc.perform(apply(get("/api/auth/csrf")))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse();
        update(response);
        Cookie xsrf = getCookie("XSRF-TOKEN");
        assertThat(xsrf).isNotNull();
        this.csrf = xsrf.getValue();
        return this.csrf;
    }

    public void update(MockHttpServletResponse response) {
        Cookie[] responseCookies = response.getCookies();
        if (responseCookies == null) {
            return;
        }
        for (Cookie cookie : responseCookies) {
            if (cookie.getMaxAge() == 0) {
                cookies.remove(cookie.getName());
            } else {
                cookies.put(cookie.getName(), cookie);
            }
        }
    }

    public Cookie getCookie(String name) {
        return cookies.get(name);
    }

    public MockHttpServletRequestBuilder apply(MockHttpServletRequestBuilder builder) {
        if (!cookies.isEmpty()) {
            builder.cookie(cookies.values().toArray(Cookie[]::new));
        }
        return builder;
    }

    public MockHttpServletRequestBuilder applyWithCsrf(MockHttpServletRequestBuilder builder) {
        return apply(builder).header("X-XSRF-TOKEN", csrf);
    }

    public MockMultipartHttpServletRequestBuilder applyWithCsrf(MockMultipartHttpServletRequestBuilder builder) {
        if (!cookies.isEmpty()) {
            builder.cookie(cookies.values().toArray(Cookie[]::new));
        }
        return builder.header("X-XSRF-TOKEN", csrf);
    }
}
