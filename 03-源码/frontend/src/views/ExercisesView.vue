<script setup lang="ts">
import { onMounted, ref, watch } from 'vue'
import { fetchExercises } from '@/api/endpoints'
import type { Exercise } from '@/api/types'

const loading = ref(false)
const list = ref<Exercise[]>([])
const muscleGroup = ref('')
const equipment = ref('')

const muscleOptions = [
  { value: 'CHEST', label: '胸部' },
  { value: 'BACK', label: '背部' },
  { value: 'LEGS', label: '腿部' },
  { value: 'SHOULDER', label: '肩部' },
  { value: 'ARMS', label: '手臂' },
  { value: 'CORE', label: '核心' },
]

const equipmentOptions = [
  { value: 'BARBELL', label: '杠铃' },
  { value: 'DUMBBELL', label: '哑铃' },
  { value: 'MACHINE', label: '固定器械' },
  { value: 'BAND', label: '弹力带' },
  { value: 'BODYWEIGHT', label: '徒手' },
]

async function load() {
  loading.value = true
  try {
    list.value = await fetchExercises({
      muscleGroup: muscleGroup.value || undefined,
      equipment: equipment.value || undefined,
    })
  } finally {
    loading.value = false
  }
}

watch([muscleGroup, equipment], load)
onMounted(load)

function difficultyStars(level: number): string {
  return '●'.repeat(Math.max(1, Math.min(4, level)))
}
</script>

<template>
  <div class="fm-page">
    <div class="fm-page__head">
      <div>
        <h2 class="fm-page__title">动作库</h2>
        <p class="fm-page__desc">按肌群与器械筛选，打卡时从同一份数据里选动作</p>
      </div>
      <el-select v-model="muscleGroup" placeholder="全部肌群" clearable style="width: 140px">
        <el-option v-for="m in muscleOptions" :key="m.value" :label="m.label" :value="m.value" />
      </el-select>
      <el-select v-model="equipment" placeholder="全部器械" clearable style="width: 150px">
        <el-option v-for="e in equipmentOptions" :key="e.value" :label="e.label" :value="e.value" />
      </el-select>
    </div>

    <div class="fm-card">
      <el-table v-loading="loading" :data="list" style="width: 100%" :border="false">
        <el-table-column prop="name" label="动作" min-width="140" />
        <el-table-column label="肌群" width="100">
          <template #default="{ row }">
            <el-tag size="small" effect="plain">{{ row.muscleGroupLabel }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="器械" width="110">
          <template #default="{ row }">{{ row.equipmentLabel }}</template>
        </el-table-column>
        <el-table-column label="难度" width="90">
          <template #default="{ row }">
            <span class="level">{{ difficultyStars(row.difficulty) }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="tips" label="动作要领" min-width="320" show-overflow-tooltip />
        <template #empty>
          <div class="fm-empty">没有符合条件的动作，换个筛选试试</div>
        </template>
      </el-table>
    </div>
  </div>
</template>

<style scoped>
.level {
  color: var(--fm-primary);
  letter-spacing: 2px;
  font-size: 10px;
}
</style>