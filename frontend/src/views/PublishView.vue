<script setup lang="ts">
import { computed, onBeforeUnmount, reactive, ref } from 'vue'
import AppIcon from '../components/AppIcon.vue'
import { conditionLabels, type BookCondition } from '../data/demo'

const form = reactive({
  title: '',
  publisher: '',
  price: '',
  condition: 'LIGHTLY_USED' as BookCondition,
  author: '',
  edition: '',
  isbn: '',
  course: '',
  major: '',
  description: '',
})
const photos = ref<{ id: number; name: string; url: string }[]>([])
const coverId = ref<number | null>(null)
const error = ref('')
const preview = ref(false)
let photoId = 0
const cover = computed(() => photos.value.find((photo) => photo.id === coverId.value))

function addPhotos(event: Event) {
  const input = event.target as HTMLInputElement
  error.value = ''
  for (const file of Array.from(input.files || [])) {
    if (photos.value.length >= 6) {
      error.value = '最多选择6张实物照片。'
      break
    }
    if (!['image/jpeg', 'image/png'].includes(file.type) || file.size > 5 * 1024 * 1024) {
      error.value = '请选择不超过5 MB的JPG或PNG图片。'
      continue
    }
    const id = ++photoId
    photos.value.push({ id, name: file.name, url: URL.createObjectURL(file) })
    if (coverId.value === null) coverId.value = id
  }
  input.value = ''
}

function removePhoto(id: number) {
  const photo = photos.value.find((item) => item.id === id)
  if (photo) URL.revokeObjectURL(photo.url)
  photos.value = photos.value.filter((item) => item.id !== id)
  if (coverId.value === id) coverId.value = photos.value[0]?.id ?? null
}

function showPreview() {
  error.value = ''
  preview.value = false
  if (!form.title.trim() || !form.publisher.trim()) {
    error.value = '请填写教材名称和出版社。'
    return
  }
  if (!/^\d+(\.\d{1,2})?$/.test(form.price)) {
    error.value = '价格须为非负数，最多两位小数。'
    return
  }
  if (!photos.value.length) {
    error.value = '请至少选择一张教材实物照片。'
    return
  }
  preview.value = true
}

onBeforeUnmount(() => photos.value.forEach((photo) => URL.revokeObjectURL(photo.url)))
</script>

<template>
  <div class="container interior-page">
    <div class="page-heading">
      <p class="eyebrow">PASS THE KNOWLEDGE ON</p>
      <h1>让教材，继续被需要。</h1>
      <p>认真描述一本书，也是对下一位读者的照顾。</p>
    </div>
    <div class="form-layout">
      <form class="surface publish-form" @submit.prevent="showPreview">
        <div class="form-section-title">
          <span>01</span>
          <h2>教材基本信息</h2>
          <small>带 * 为必填</small>
        </div>
        <div class="form-grid">
          <label class="field field-full"
            >教材名称 *<input
              v-model="form.title"
              required
              maxlength="100"
              placeholder="例如：高等数学（上册）" /></label
          ><label class="field"
            >出版社 *<input
              v-model="form.publisher"
              required
              maxlength="100"
              placeholder="请输入出版社" /></label
          ><label class="field"
            >作者 / 主编<input v-model="form.author" maxlength="100" placeholder="选填" /></label
          ><label class="field"
            >出售价格（元）*<input
              v-model="form.price"
              required
              type="number"
              min="0"
              max="9999999999.99"
              step="0.01"
              placeholder="0.00"
            /><small>允许0元赠送</small></label
          ><label class="field"
            >教材成色 *<select v-model="form.condition">
              <option v-for="(label, value) in conditionLabels" :key="value" :value="value">
                {{ label }}
              </option>
            </select></label
          ><label class="field"
            >教材版本<input
              v-model="form.edition"
              maxlength="100"
              placeholder="不确定可留空" /></label
          ><label class="field"
            >ISBN<input v-model="form.isbn" maxlength="32" placeholder="选填" /></label
          ><label class="field"
            >适用课程<input
              v-model="form.course"
              maxlength="100"
              placeholder="自行填写，选填" /></label
          ><label class="field"
            >适用专业<input v-model="form.major" maxlength="100" placeholder="自行填写，选填"
          /></label>
        </div>
        <div class="form-section-title">
          <span>02</span>
          <h2>教材实物照片</h2>
        </div>
        <div class="upload-area">
          <AppIcon name="upload" :size="28" /><strong>选几张照片，让教材更真实</strong>
          <p>JPG / PNG · 单张不超过5 MB · 共1～6张</p>
          <label class="button button-secondary file-picker"
            >选择照片<input
              aria-label="选择教材实物照片"
              type="file"
              accept="image/jpeg,image/png"
              multiple
              @change="addPhotos"
          /></label>
        </div>
        <div v-if="photos.length" class="photo-grid">
          <div v-for="photo in photos" :key="photo.id" class="photo-item">
            <img :src="photo.url" :alt="photo.name" /><button
              type="button"
              class="photo-remove"
              :aria-label="`移除${photo.name}`"
              @click="removePhoto(photo.id)"
            >
              <AppIcon name="close" :size="15" /></button
            ><label
              ><input v-model="coverId" type="radio" :value="photo.id" name="cover" />{{
                coverId === photo.id ? '实物封面' : '设为封面'
              }}</label
            >
          </div>
        </div>
        <div class="form-section-title">
          <span>03</span>
          <h2>补充说明</h2>
        </div>
        <label class="field"
          >使用情况<textarea
            v-model="form.description"
            rows="4"
            maxlength="500"
            placeholder="可以说说笔记、划线、折角和破损情况……"
          ></textarea
          ><small class="character-count">{{ form.description.length }} / 500</small></label
        >
        <p v-if="error" class="inline-error" role="alert">{{ error }}</p>
        <div class="form-footer">
          <span>页面参考：照片仅在本地预览，不上传或保存。</span
          ><button class="button button-primary" type="submit">
            预览发布信息<AppIcon name="arrow" :size="17" />
          </button>
        </div>
      </form>
      <aside class="publish-aside">
        <div class="aside-card">
          <span class="aside-icon"><AppIcon name="leaf" :size="25" /></span>
          <h2>一本书的下一程</h2>
          <p>每条发布只对应一本实物教材。描述越清晰，越容易遇见合适的同学。</p>
          <ul>
            <li>拍一张清楚的实物封面</li>
            <li>如实说明笔记及使用痕迹</li>
            <li>核对教材的版本与出版社</li>
            <li>接受预约后再沟通交接</li>
          </ul>
        </div>
        <div v-if="preview" class="surface preview-card" role="status">
          <span class="badge badge-green">本地预览</span
          ><img v-if="cover" :src="cover.url" alt="所选实物封面预览" />
          <h3>{{ form.title }}</h3>
          <p>{{ form.publisher }} · {{ conditionLabels[form.condition] }}</p>
          <strong class="book-price">¥{{ Number(form.price).toFixed(2) }}</strong>
          <p class="muted">尚未发布。此预览用于核对表单和卡片样式。</p>
        </div>
      </aside>
    </div>
  </div>
</template>
