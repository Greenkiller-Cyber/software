package com.fitmate.stats.application;

import com.fitmate.common.BizException;
import com.fitmate.common.ErrorCode;
import com.fitmate.stats.application.dto.MuscleBalanceVO;
import com.fitmate.stats.domain.MuscleShare;
import com.fitmate.stats.domain.WeeklyReportQueryRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 肌群平衡分析的规则边界。
 *
 * <p>重点不在"算得对"，而在三件容易做错的事：
 * 没练的肌群要出现、占比要用组数而不是容量、基准必须跟着数据一起说清楚。
 */
class MuscleBalanceServiceTest {

    private FakeQueryRepository repository = new FakeQueryRepository();
    private final MuscleBalanceService service = new MuscleBalanceService(repository);

    private MuscleShare share(String muscle, int sets, int tonnage) {
        return new MuscleShare(muscle, BigDecimal.valueOf(tonnage), sets);
    }

    @Test
    @DisplayName("六个肌群全部返回，没练过的也在（否则看不出「我从没练腿」）")
    void returnsAllSixGroups() {
        repository.shares = List.of(share("CHEST", 12, 2400), share("BACK", 12, 3000));

        MuscleBalanceVO vo = service.balance(1L, null, null);

        assertEquals(6, vo.groups().size());
        assertTrue(vo.groups().stream().anyMatch(g -> "LEGS".equals(g.muscle()) && g.sets() == 0));
    }

    @Test
    @DisplayName("占比按组数算，不按容量：容量高不等于投入多")
    void shareUsesSetsNotTonnage() {
        // 腿 10 组 5000kg、胸 30 组 1800kg；按组数胸应是多数
        repository.shares = List.of(share("LEGS", 10, 5000), share("CHEST", 30, 1800));

        MuscleBalanceVO vo = service.balance(1L, null, null);

        MuscleBalanceVO.GroupBalance chest = vo.groups().get(0);
        assertEquals("CHEST", chest.muscle(), "组数最多的排第一");
        assertEquals(75.0, chest.share());
    }

    @Test
    @DisplayName("偏差提示基于「均分 ±50%」：低于 8.3% 偏少、高于 25% 偏多")
    void flagsUnderAndOver() {
        repository.shares = List.of(share("CHEST", 90, 9000), share("BACK", 5, 500), share("LEGS", 5, 500));

        MuscleBalanceVO vo = service.balance(1L, null, null);

        assertEquals("OVER", levelOf(vo, "CHEST"));
        assertEquals("UNDER", levelOf(vo, "BACK"));
        assertTrue(vo.advice().stream().anyMatch(a -> a.contains("偏高")), "偏多要有提示");
        assertTrue(vo.advice().stream().anyMatch(a -> a.contains("完全没有练到")), "没练的肌群要单独提示");
    }

    @Test
    @DisplayName("没有训练记录：不报错，返回零值并给一句可执行的话")
    void handlesEmptyRange() {
        repository.shares = List.of();

        MuscleBalanceVO vo = service.balance(1L, null, null);

        assertEquals(0, vo.totalSets());
        assertNull(vo.balanceIndex(), "没有数据时不给「平衡指数」这种看起来精确的假数字");
        assertEquals(6, vo.groups().size());
        assertTrue(vo.advice().get(0).contains("先开始练"));
    }

    @Test
    @DisplayName("只有两个肌群有数据时，平衡指数 = 最多 / 最少")
    void balanceIndexIsMaxOverMin() {
        repository.shares = List.of(share("CHEST", 40, 4000), share("BACK", 10, 1000));

        MuscleBalanceVO vo = service.balance(1L, null, null);

        assertNotNull(vo.balanceIndex());
        assertEquals(4.0, vo.balanceIndex());
    }

    @Test
    @DisplayName("基准说明跟着数据返回，避免被当成运动科学标准")
    void alwaysCarriesBaselineText() {
        repository.shares = List.of(share("CHEST", 10, 1000));

        MuscleBalanceVO vo = service.balance(1L, null, null);

        assertTrue(vo.baseline().contains("均分"));
        assertTrue(vo.baseline().contains("不是训练学标准"));
    }

    @Test
    @DisplayName("参数校验：起止倒置 400、跨度超 180 天 400")
    void validatesRange() {
        LocalDate today = LocalDate.now();

        assertEquals(ErrorCode.PARAM_INVALID, assertThrows(BizException.class,
                () -> service.balance(1L, today, today.minusDays(1))).getErrorCode());
        assertEquals(ErrorCode.PARAM_INVALID, assertThrows(BizException.class,
                () -> service.balance(1L, today.minusDays(200), today)).getErrorCode());
    }

    @Test
    @DisplayName("默认窗口是近 4 周（28 天）")
    void defaultsToFourWeeks() {
        repository.shares = List.of(share("CHEST", 3, 300));

        MuscleBalanceVO vo = service.balance(1L, null, null);

        LocalDate to = LocalDate.now();
        assertEquals(to.toString(), vo.to());
        assertEquals(to.minusDays(27).toString(), vo.from());
    }

    private String levelOf(MuscleBalanceVO vo, String muscle) {
        return vo.groups().stream()
                .filter(g -> muscle.equals(g.muscle()))
                .findFirst()
                .map(MuscleBalanceVO.GroupBalance::level)
                .orElse("MISSING");
    }

    private static class FakeQueryRepository implements WeeklyReportQueryRepository {

        private List<MuscleShare> shares = new ArrayList<>();

        @Override
        public List<MuscleShare> muscleShares(Long memberId, LocalDate from, LocalDate to) {
            return shares;
        }

        @Override
        public PlanProgress planProgress(Long memberId, LocalDate from, LocalDate to) {
            return PlanProgress.empty();
        }
    }
}