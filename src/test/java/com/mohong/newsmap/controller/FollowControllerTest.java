package com.mohong.newsmap.controller;

import com.mohong.newsmap.dto.FollowDTO;
import com.mohong.newsmap.service.FollowService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * FollowController 层测试（standalone MockMvc + Mockito）。
 */
@ExtendWith(MockitoExtension.class)
class FollowControllerTest {

    @Mock
    private FollowService followService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new FollowController(followService)).build();
    }

    @Test
    @DisplayName("GET /api/follows：未登录返回 401")
    void listRequiresLogin() throws Exception {
        mockMvc.perform(get("/api/follows"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("请先登录"));

        verifyNoInteractions(followService);
    }

    @Test
    @DisplayName("GET /api/follows：返回订阅列表")
    void listReturnsFollows() throws Exception {
        FollowDTO dto = new FollowDTO();
        dto.setId(1L);
        dto.setType("COUNTRY");
        dto.setTargetValue("CN");
        dto.setLabel("中国");
        when(followService.list("alice")).thenReturn(List.of(dto));

        mockMvc.perform(get("/api/follows").principal(authentication("alice")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].label").value("中国"))
                .andExpect(jsonPath("$[0].type").value("COUNTRY"));
    }

    @Test
    @DisplayName("POST /api/follows：业务校验异常转 400")
    void addConvertsValidationError() throws Exception {
        when(followService.add("alice", "TAG", "x"))
                .thenThrow(new IllegalArgumentException("不支持的订阅类型"));

        mockMvc.perform(post("/api/follows")
                        .principal(authentication("alice"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"TAG\",\"targetValue\":\"x\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("不支持的订阅类型"));
    }

    @Test
    @DisplayName("DELETE /api/follows/{id}：删除失败返回 404")
    void removeMissingReturnsNotFound() throws Exception {
        when(followService.remove("alice", 9L)).thenReturn(false);

        mockMvc.perform(delete("/api/follows/9").principal(authentication("alice")))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("DELETE /api/follows/{id}：删除成功返回 success")
    void removeSucceeds() throws Exception {
        when(followService.remove("alice", 9L)).thenReturn(true);

        mockMvc.perform(delete("/api/follows/9").principal(authentication("alice")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    @DisplayName("POST /api/follows/seen-all：全部标记已读")
    void markAllSeenSucceeds() throws Exception {
        mockMvc.perform(post("/api/follows/seen-all").principal(authentication("alice")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        verify(followService).markAllSeen("alice");
    }

    private static Authentication authentication(String username) {
        User user = new User(username, "pwd", true, true, true, true,
                List.of(new SimpleGrantedAuthority("ROLE_USER")));
        return new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities());
    }
}
