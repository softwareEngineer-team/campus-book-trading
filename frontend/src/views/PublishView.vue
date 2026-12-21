<script setup lang="ts">
import { onBeforeUnmount, reactive, ref, watch } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import { ApiError } from '../api/http'
import { listingDetail, pricingReference, saveListing, uploadListingPhoto } from '../api/listings'
import AppIcon from '../components/AppIcon.vue'
import { conditionLabels, type BookCondition } from '../data/demo'
import { returnToPreviousPage } from '../router/back'

const props = defineProps<{ id?: string }>()
const route = useRoute()
const router = useRouter()

function leaveEdit() {
  return returnToPreviousPage(router, { name: 'listing-detail', params: { id: props.id } })
}
const emptyForm = () => ({
  title: '',
  publisher: '',
  price: '' as string | number,
  condition: 'LIGHTLY_USED' as BookCondition,
  author: '',
  edition: '',
  isbn: '',
  course: '',
  major: '',
  description: '',
})
const form = reactive(emptyForm())
const photos = ref<{ id: number; name: string; url: string }[]>([])
const coverId = ref<number | null>(null)
const error = ref('')
const uploadErrors = ref<string[]>([])
const loading = ref(false)
const uploading = ref(false)
const saving = ref(false)
const blocked = ref(false)
const pricing = ref<Awaited<ReturnType<typeof pricingReference>>>()
const pricingMessage = ref('')
const pricingRetry = ref(0)
let lastPublish: { body: string; key: string } | undefined
let formVersion = 0

onBeforeUnmount(() => {
  formVersion++
})

function showError(cause: unknown, fallback: string) {
  error.value = cause instanceof ApiError ? cause.message : fallback
  if (cause instanceof ApiError && cause.status === 401) {
    void router.push({ name: 'login', query: { redirect: route.fullPath } })
  }
}

async function loadEdit(id: string, version: number, conflictMessage?: string) {
  loading.value = true
  blocked.value = true
  try {
    const detail = await listingDetail(id)
    if (version !== formVersion) return
    if (!detail.canEdit) {
      error.value = conflictMessage ?? '当前账号或教材状态不允许编辑，请在我的教材中查看最新状态。'
      return
    }
    const book = detail.listing
    Object.assign(form, {
      title: book.title,
      publisher: book.publisher,
      price: book.price,
      condition: book.condition,
      author: book.author ?? '',
      edition: book.edition ?? '',
      isbn: book.isbn ?? '',
      course: book.course ?? '',
      major: book.major ?? '',
      description: book.description ?? '',
    })
    photos.value = detail.photos.map((photo, index) => ({
      id: photo.id,
      url: photo.url,
      name: `实物照片 ${index + 1}`,
    }))
    coverId.value = book.coverImageId ?? null
    error.value = conflictMessage ?? ''
    blocked.value = false
  } catch (cause) {
    if (version === formVersion) showError(cause, '无法加载教材')
  } finally {
    if (version === formVersion) loading.value = false
  }
}

watch(
  () => props.id,
  (id) => {
    const version = ++formVersion
    Object.assign(form, emptyForm())
    photos.value = []
    coverId.value = null
    error.value = ''
    uploadErrors.value = []
    blocked.value = false
    loading.value = false
    uploading.value = false
    saving.value = false
    lastPublish = undefined
    if (id) void loadEdit(id, version)
  },
  { immediate: true },
)

watch(
  () => [form.title.trim(), form.publisher.trim(), pricingRetry.value] as const,
  ([title, publisher], _, onCleanup) => {
    pricing.value = undefined
    pricingMessage.value = ''
    if (!title || !publisher) return
    let current = true
    pricingMessage.value = '正在查询同名教材价格…'
    const timer = window.setTimeout(async () => {
      try {
        const result = await pricingReference(title, publisher)
        if (!current) return
        if (!Number.isInteger(result.count) || result.count < 0) {
          throw new Error('Invalid pricing reference')
        }
        pricing.value = result
        pricingMessage.value = result.count
          ? ''
          : '暂无其他同学发布的同名、同出版社在售教材，不影响发布。'
      } catch {
        if (current) pricingMessage.value = '暂时无法获取定价参考，你仍可自行定价。'
      }
    }, 350)
    onCleanup(() => {
      current = false
      window.clearTimeout(timer)
    })
  },
)

async function addPhotos(event: Event) {
  const input = event.target as HTMLInputElement
  const files = Array.from(input.files ?? [])
  input.value = ''
  const version = formVersion
  uploadErrors.value = []
  uploading.value = true
  try {
    for (const file of files) {
      if (photos.value.length >= 6) {
        uploadErrors.value.push('最多上传6张实物照片。')
        break
      }
      try {
        const result = await uploadListingPhoto(file)
        if (version !== formVersion) return
        photos.value.push({ ...result, name: file.name })
        coverId.value ??= result.id
      } catch (cause) {
        if (version !== formVersion) return
        if (cause instanceof ApiError && cause.status === 401) {
          showError(cause, '请先登录')
          return
        }
        const reason =
          cause instanceof ApiError
            ? cause.status === 413
              ? '单张图片不能超过 5 MB'
              : cause.message
            : '上传失败'
        uploadErrors.value.push(`${file.name}：${reason}`)
      }
    }
  } finally {
    if (version === formVersion) uploading.value = false
  }
}

function removePhoto(id: number) {
  photos.value = photos.value.filter((item) => item.id !== id)
  if (coverId.value === id) coverId.value = photos.value[0]?.id ?? null
}

async function submitListing() {
  if (saving.value || uploading.value || loading.value || blocked.value) return
  error.value = ''
  if (!form.title.trim() || !form.publisher.trim()) {
    error.value = '请填写教材名称和出版社。'
    return
  }
  if (!form.isbn.trim()) {
    error.value = '请填写 ISBN。'
    return
  }
  if (!/^(?:[0-9]{9}[0-9Xx]|97[89][0-9]{10})$/.test(form.isbn.replace(/[- ]/g, ''))) {
    error.value = 'ISBN 须符合 ISBN-10 或 ISBN-13 格式。'
    return
  }
  if (!/^\d+(\.\d{1,2})?$/.test(String(form.price))) {
    error.value = '价格须为非负数，最多两位小数。'
    return
  }
  if (coverId.value === null) {
    error.value = '请至少上传一张实物照片并指定封面。'
    return
  }

  const payload = {
    ...form,
    isbn: form.isbn.trim(),
    price: Number(form.price),
    coverId: coverId.value,
    photoIds: photos.value.map((photo) => photo.id),
  }
  const id = props.id
  if (!id) {
    const body = JSON.stringify(payload)
    if (lastPublish?.body !== body) lastPublish = { body, key: crypto.randomUUID() }
  }
  const version = formVersion
  saving.value = true
  try {
    const result = await saveListing(payload, id, lastPublish?.key)
    if (version !== formVersion) return
    if (id) {
      await leaveEdit()
    } else {
      await router.replace({
        name: 'listing-detail',
        params: { id: result.id },
        query: { from: 'my-listings' },
      })
    }
  } catch (cause) {
    if (version !== formVersion) return
    if (id && cause instanceof ApiError && cause.status === 409) {
      await loadEdit(id, version, cause.message)
    } else {
      showError(cause, '教材保存失败')
    }
  } finally {
    if (version === formVersion) saving.value = false
  }
}
</script>
<template>
  <div class="container interior-page">
    <div class="page-heading heading-with-action">
      <h1>{{ id ? '编辑教材' : '发布教材' }}</h1>
    </div>
    <p v-if="loading" role="status">正在加载教材…</p>
    <p v-else-if="blocked" class="inline-error" role="alert">{{ error }}</p>
    <div v-else class="form-layout">
      <form
        class="surface publish-form"
        @submit.prevent="submitListing"
        :aria-busy="saving || uploading"
      >
        <div class="form-section-title">
          <h2>教材基本信息</h2>
          <small>* 为必填项</small>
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
            >ISBN *<input
              v-model="form.isbn"
              required
              maxlength="32"
              placeholder="请输入教材 ISBN" /></label
          ><label class="field"
            >出售价格（元） *<input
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
            >作者 / 主编<input v-model="form.author" maxlength="100" placeholder="选填" /></label
          ><label class="field"
            >教材版本<input
              v-model="form.edition"
              maxlength="100"
              placeholder="不确定可留空" /></label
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
          <h2>教材实物照片 *</h2>
        </div>
        <div class="upload-area">
          <AppIcon name="upload" :size="28" /><strong>至少上传一张实物照片并指定封面</strong>
          <p>JPG / PNG · 单张不超过5 MB · 共1～6张</p>
          <label class="button button-secondary file-picker"
            >选择照片<input
              aria-label="选择教材实物照片"
              type="file"
              accept="image/jpeg,image/png"
              multiple
              :disabled="uploading || saving || photos.length >= 6"
              @change="addPhotos"
          /></label>
        </div>
        <p v-if="uploading" role="status">正在上传照片…</p>
        <p v-for="(message, index) in uploadErrors" :key="index" class="inline-error" role="alert">
          {{ message }}
        </p>
        <div v-if="photos.length" class="photo-grid">
          <div v-for="photo in photos" :key="photo.id" class="photo-item">
            <img :src="photo.url" :alt="photo.name" /><button
              type="button"
              class="photo-remove"
              :aria-label="`移除${photo.name}`"
              :disabled="saving || uploading"
              @click="removePhoto(photo.id)"
            >
              <AppIcon name="close" :size="15" /></button
            ><label
              ><input
                v-model="coverId"
                type="radio"
                :value="photo.id"
                name="cover"
                :disabled="saving || uploading"
              />{{ coverId === photo.id ? '实物封面' : '设为封面' }}</label
            >
          </div>
        </div>
        <div class="form-section-title">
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
          <button class="button button-primary" type="submit" :disabled="saving || uploading">
            {{ saving ? '正在保存…' : id ? '保存修改' : '发布教材' }}
            <AppIcon name="arrow" :size="17" />
          </button>
        </div>
      </form>
      <aside class="publish-aside">
        <div class="surface preview-card pricing-aside" aria-live="polite">
          <span class="eyebrow">PRICE REFERENCE</span>
          <h2>定价参考</h2>
          <p class="muted">
            按教材名称和出版社精确匹配，只参考其他同学的在售教材，不包含你自己的发布。
          </p>
          <template v-if="pricing?.count">
            <p class="pricing-count">找到 {{ pricing.count }} 本参考教材</p>
            <dl class="pricing-stats">
              <div>
                <dt>最低价</dt>
                <dd>¥{{ Number(pricing.minimum).toFixed(2) }}</dd>
              </div>
              <div>
                <dt>最高价</dt>
                <dd>¥{{ Number(pricing.maximum).toFixed(2) }}</dd>
              </div>
              <div>
                <dt>平均价</dt>
                <dd>¥{{ Number(pricing.average).toFixed(2) }}</dd>
              </div>
            </dl>
            <ul class="pricing-records">
              <li v-for="item in pricing.items" :key="item.id">
                <RouterLink :to="'/listings/' + item.id"
                  >{{ item.edition || '版本未填写' }} · {{ conditionLabels[item.condition]
                  }}<strong>¥{{ Number(item.price).toFixed(2) }}</strong></RouterLink
                >
              </li>
            </ul>
          </template>
          <p v-else class="pricing-empty" role="status">
            {{ pricingMessage || '填写教材名称和出版社后，自动查询参考价格。' }}
          </p>
          <button
            v-if="form.title.trim() && form.publisher.trim()"
            type="button"
            class="button button-secondary button-small"
            @click="pricingRetry++"
          >
            重新查询
          </button>
          <p class="pricing-footnote">参考价格仅供比较，售价由你决定。</p>
        </div>
      </aside>
    </div>
  </div>
</template>
