package com.mohong.newsmap.controller;

import com.mohong.newsmap.entity.UserBookmark;
import com.mohong.newsmap.repository.UserBookmarkRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * BookmarkController 层测试（standalone MockMvc + Mockito）。
 */
@ExtendWith(MockitoExtension.class)
class BookmarkControllerTest {

    @Mock
    private UserBookmarkRepository bookmarkRepository;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new BookmarkController(bookmarkRepository)).build();
    }

    @Test
    @DisplayName("GET /api/bookmarks：未登录返回 401")
    void listRequiresLogin() throws Exception {
        mockMvc.perform(get("/api/bookmarks"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("请先登录"));

        verifyNoInteractions(bookmarkRepository);
    }

    @Test
    @DisplayName("GET /api/bookmarks：返回当前用户收藏的新闻 id 列表")
    void listReturnsNewsIds() throws Exception {
        when(bookmarkRepository.findByUsernameOrderByCreatedAtDesc("alice"))
                .thenReturn(List.of(bookmark(11L), bookmark(22L)));

        mockMvc.perform(get("/api/bookmarks").principal(authentication("alice")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0]").value(11))
                .andExpect(jsonPath("$[1]").value(22));
    }

    @Test
    @DisplayName("POST /api/bookmarks/{id}：未收藏时写入新记录")
    void addCreatesBookmarkWhenAbsent() throws Exception {
        when(bookmarkRepository.findByUsernameAndNewsId("alice", 5L)).thenReturn(Optional.empty());

        mockMvc.perform(post("/api/bookmarks/5").principal(authentication("alice")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        ArgumentCaptor<UserBookmark> captor = ArgumentCaptor.forClass(UserBookmark.class);
        verify(bookmarkRepository).save(captor.capture());
        assertEquals("alice", captor.getValue().getUsername());
        assertEquals(5L, captor.getValue().getNewsId());
    }

    @Test
    @DisplayName("POST /api/bookmarks/{id}：已收藏时幂等，不再写库")
    void addIsIdempotent() throws Exception {
        when(bookmarkRepository.findByUsernameAndNewsId("alice", 5L))
                .thenReturn(Optional.of(bookmark(5L)));

        mockMvc.perform(post("/api/bookmarks/5").principal(authentication("alice")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        verify(bookmarkRepository, never()).save(any(UserBookmark.class));
    }

    @Test
    @DisplayName("DELETE /api/bookmarks/{id}：删除调用与成功响应")
    void removeDeletesBookmark() throws Exception {
        mockMvc.perform(delete("/api/bookmarks/7").principal(authentication("alice")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        verify(bookmarkRepository).deleteByUsernameAndNewsId("alice", 7L);
    }

    private static UserBookmark bookmark(Long newsId) {
        UserBookmark bookmark = new UserBookmark();
        bookmark.setUsername("alice");
        bookmark.setNewsId(newsId);
        return bookmark;
    }

    private static Authentication authentication(String username) {
        User user = new User(username, "pwd", true, true, true, true,
                List.of(new SimpleGrantedAuthority("ROLE_USER")));
        return new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities());
    }
}
