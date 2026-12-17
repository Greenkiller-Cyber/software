package com.fitmate.exercise.application;

import com.fitmate.common.BizException;
import com.fitmate.common.ErrorCode;
import com.fitmate.exercise.application.dto.ExerciseVO;
import com.fitmate.exercise.controller.dto.ExerciseSaveRequest;
import com.fitmate.exercise.domain.Equipment;
import com.fitmate.exercise.domain.Exercise;
import com.fitmate.exercise.domain.ExerciseRepository;
import com.fitmate.exercise.domain.MuscleGroup;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 动作库管理服务（仅管理端可用）。
 *
 * <p>设计取舍：
 * <ul>
 *   <li><b>删除 = 停用</b>：动作被历史计划与模板引用，物理删除会让旧记录只剩一个 id。
 *       停用后不再出现在"可选动作"里，但名字仍能查到。</li>
 *   <li><b>重名拦截在应用层</b>：数据库有 uk_name 兜底，但让它抛
 *       DataIntegrityViolationException 会变成 500，用户看到的是"服务器错误"，
 *       分不清是重名还是别的问题。</li>
 * </ul>
 */
@Service
public class ExerciseAdminService {

    private final ExerciseRepository exerciseRepository;

    public ExerciseAdminService(ExerciseRepository exerciseRepository) {
        this.exerciseRepository = exerciseRepository;
    }

    @Transactional
    public ExerciseVO create(ExerciseSaveRequest request) {
        String name = request.name().trim();
        exerciseRepository.findByName(name).ifPresent(existing -> {
            throw new BizException(ErrorCode.CONFLICT, "已存在同名动作：" + name);
        });

        Exercise saved = exerciseRepository.create(new Exercise(
                null, name, parseMuscleGroup(request.muscleGroup()),
                parseEquipment(request.equipment()), request.difficulty(),
                trimToNull(request.demoUrl()), trimToNull(request.tips()), true));
        return toVO(saved);
    }

    @Transactional
    public ExerciseVO update(Long id, ExerciseSaveRequest request) {
        Exercise existing = exerciseRepository.findById(id)
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "动作不存在：" + id));

        String name = request.name().trim();
        exerciseRepository.findByName(name)
                .filter(other -> !other.id().equals(existing.id()))
                .ifPresent(other -> {
                    throw new BizException(ErrorCode.CONFLICT, "已存在同名动作：" + name);
                });

        exerciseRepository.update(new Exercise(
                existing.id(), name, parseMuscleGroup(request.muscleGroup()),
                parseEquipment(request.equipment()), request.difficulty(),
                trimToNull(request.demoUrl()), trimToNull(request.tips()), existing.enabled()));

        return exerciseRepository.findById(id).map(this::toVO)
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "动作不存在：" + id));
    }

    @Transactional
    public void disable(Long id) {
        Exercise existing = exerciseRepository.findById(id)
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "动作不存在：" + id));
        exerciseRepository.disable(existing.id());
    }

    @Transactional
    public void enable(Long id) {
        Exercise existing = exerciseRepository.findById(id)
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "动作不存在：" + id));
        exerciseRepository.enable(existing.id());
    }

    private MuscleGroup parseMuscleGroup(String raw) {
        try {
            return MuscleGroup.valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new BizException(ErrorCode.PARAM_INVALID,
                    "肌群只能是 CHEST / BACK / LEGS / SHOULDER / ARMS / CORE");
        }
    }

    private Equipment parseEquipment(String raw) {
        try {
            return Equipment.valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new BizException(ErrorCode.PARAM_INVALID,
                    "器械只能是 BARBELL / DUMBBELL / MACHINE / BAND / BODYWEIGHT");
        }
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private ExerciseVO toVO(Exercise e) {
        return new ExerciseVO(
                e.id(),
                e.name(),
                e.muscleGroup() == null ? null : e.muscleGroup().name(),
                e.muscleGroup() == null ? null : e.muscleGroup().getLabel(),
                e.equipment() == null ? null : e.equipment().name(),
                e.equipment() == null ? null : e.equipment().getLabel(),
                e.difficulty(),
                e.tips(),
                e.demoUrl(),
                e.enabled()
        );
    }
}