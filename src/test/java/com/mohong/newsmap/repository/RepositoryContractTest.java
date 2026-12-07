package com.mohong.newsmap.repository;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 仓库接口「契约」测试。
 *
 * <p>Spring Data 派生查询的方法名本身就是要执行的查询：改名、改参数类型或改返回类型
 * 都会在运行时才炸（启动期 QueryCreationException 或调用期 ClassCastException）。
 * 这里用反射把关键方法与签名钉住，成本极低、不依赖数据库与网络，能在编译/单测阶段
 * 提前发现无意的重命名或签名漂移。</p>
 *
 * <p>注意：本类只校验接口契约，不执行任何 SQL。真正的 SQL / 派生查询行为需要
 * {@code @DataJpaTest} + H2（本次未提供，原因见交付报告）。</p>
 */
class RepositoryContractTest {

    private static Method method(Class<?> type, String name, Class<?>... parameterTypes) {
        try {
            return type.getMethod(name, parameterTypes);
        } catch (NoSuchMethodException e) {
            throw new AssertionError("缺少方法 " + type.getSimpleName() + "." + name + "，派生查询契约已被破坏", e);
        }
    }

    @Test
    @DisplayName("AdminUserRepository 保留登录/注册用的派生查询与角色统计查询")
    void adminUserRepositoryKeepsAuthQueries() {
        assertEquals(Optional.class, method(AdminUserRepository.class, "findByUsername", String.class).getReturnType());
        assertEquals(boolean.class, method(AdminUserRepository.class, "existsByUsername", String.class).getReturnType());
        assertEquals(Optional.class, method(AdminUserRepository.class, "findByEmail", String.class).getReturnType());
        assertEquals(boolean.class, method(AdminUserRepository.class, "existsByEmail", String.class).getReturnType());
        assertEquals(Optional.class, method(AdminUserRepository.class, "findByPhone", String.class).getReturnType());
        assertEquals(boolean.class, method(AdminUserRepository.class, "existsByPhone", String.class).getReturnType());

        Method countByRole = method(AdminUserRepository.class, "countByRole");
        assertEquals(List.class, countByRole.getReturnType());
        assertNotNull(countByRole.getAnnotation(org.springframework.data.jpa.repository.Query.class),
                "countByRole 必须保留显式 @Query，否则无法按 role 分组统计");
    }

    @Test
    @DisplayName("UserBookmarkRepository 保留书签增删查的派生查询")
    void userBookmarkRepositoryKeepsBookmarkQueries() {
        assertEquals(List.class,
                method(UserBookmarkRepository.class, "findByUsernameOrderByCreatedAtDesc", String.class).getReturnType());
        assertEquals(Optional.class,
                method(UserBookmarkRepository.class, "findByUsernameAndNewsId", String.class, Long.class).getReturnType());
        assertEquals(void.class,
                method(UserBookmarkRepository.class, "deleteByUsernameAndNewsId", String.class, Long.class).getReturnType());
        assertEquals(long.class,
                method(UserBookmarkRepository.class, "countByUsername", String.class).getReturnType());
    }

    @Test
    @DisplayName("CountryRepository 保留按 code 查询与排除 GLOBAL 的排序查询")
    void countryRepositoryKeepsCountryQueries() {
        assertEquals(Optional.class, method(CountryRepository.class, "findByCode", String.class).getReturnType());
        assertEquals(List.class,
                method(CountryRepository.class, "findByCodeNotOrderBySortOrderAscIdAsc", String.class).getReturnType());
    }

    @Test
    @DisplayName("NewsEventRepository 保留列表/详情/时间窗查询签名")
    void newsEventRepositoryKeepsEventQueries() {
        assertEquals(Optional.class,
                method(NewsEventRepository.class, "findWithCountryById", Long.class).getReturnType());
        assertEquals(List.class,
                method(NewsEventRepository.class, "findActiveSinceWithCountry", LocalDateTime.class).getReturnType());
    }

    @Test
    @DisplayName("NewsItemRepository 保留按事件取新闻的查询")
    void newsItemRepositoryKeepsNewsQueries() {
        assertEquals(List.class,
                method(NewsItemRepository.class, "findActiveByEventId", Long.class).getReturnType());
    }

    @Test
    @DisplayName("FetchRoundRepository 保留按时间窗聚合抓取轮次的原生查询")
    void fetchRoundRepositoryKeepsRoundQueries() {
        Method findRoundsSince = method(FetchRoundRepository.class, "findRoundsSince", LocalDateTime.class);
        assertEquals(List.class, findRoundsSince.getReturnType());
        assertTrue(findRoundsSince.getGenericReturnType().getTypeName().contains("Object[]"),
                "findRoundsSince 必须返回 Object[] 行，管理端历史曲线依赖列序");
    }
}
