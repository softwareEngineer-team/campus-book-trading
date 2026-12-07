<script setup lang="ts">
import { computed, ref } from 'vue'
import { RouterLink } from 'vue-router'
import AppIcon from '../components/AppIcon.vue'
import BookCard from '../components/BookCard.vue'
import { conditionLabels, demoBooks } from '../data/demo'

const searchText = ref('')
const keyword = ref('')
const status = ref('')
const condition = ref('')
const sort = ref('recent')
const edition = ref('')
const course = ref('')
const advanced = ref(false)
const includeSupplement = ref(true)

const results = computed(() => {
  const candidates = demoBooks
    .filter(
      (book) =>
        book.title.toLowerCase().includes(keyword.value.trim().toLowerCase()) &&
        (!status.value || book.status === status.value) &&
        (!condition.value || book.condition === condition.value) &&
        (!edition.value.trim() ||
          book.edition === null ||
          book.edition.includes(edition.value.trim())) &&
        (!course.value.trim() || book.course === null || book.course.includes(course.value.trim())),
    )
    .map((book) => ({
      book,
      missing: [
        ...(edition.value.trim() && book.edition === null ? ['版本'] : []),
        ...(course.value.trim() && book.course === null ? ['课程'] : []),
      ],
    }))
  const strict = candidates.filter((item) => !item.missing.length)
  if (sort.value !== 'recent')
    strict.sort(
      (a, b) =>
        (Number(a.book.price) - Number(b.book.price)) * (sort.value === 'priceAsc' ? 1 : -1) ||
        a.book.id - b.book.id,
    )
  const supplemental = candidates
    .filter((item) => item.missing.length)
    .sort((a, b) => a.missing.length - b.missing.length || a.book.id - b.book.id)
  return { strict, supplemental: includeSupplement.value ? supplemental : [] }
})

const total = computed(() => results.value.strict.length + results.value.supplemental.length)

function resetFilters() {
  searchText.value =
    keyword.value =
    status.value =
    condition.value =
    edition.value =
    course.value =
      ''
  sort.value = 'recent'
  includeSupplement.value = true
}
</script>

<template>
  <div class="container explore-page">
    <section class="hero">
      <div class="hero-copy">
        <p class="eyebrow"><span class="tiny-line"></span>一本旧书，一场新的相遇</p>
        <h1>旧书新知，<br />下一页<span class="hero-highlight">见。</span></h1>
        <p class="hero-description">
          让闲置的教材，遇见正需要它的你。<br />在熟悉的校园，把知识传递下去。
        </p>
        <div class="hero-links">
          <a href="#book-market" class="button button-primary"
            >找一本好书<AppIcon name="arrow" :size="17" /></a
          ><RouterLink to="/publish" class="text-link"
            >让我的教材继续发光 <span>↗</span></RouterLink
          >
        </div>
        <div class="hero-note">
          <AppIcon name="leaf" :size="16" /><span>循环使用教材，让每一次学习更轻盈</span>
        </div>
      </div>
      <div class="hero-illustration" aria-hidden="true">
        <span class="orbit orbit-one"></span><span class="orbit orbit-two"></span>
        <span class="illustration-spark spark-one">✳</span
        ><span class="illustration-spark spark-two">＋</span>
        <div class="hero-book hero-book-back">
          <span>THE NEXT<br />CHAPTER</span><i>知识，值得再读一次。</i>
        </div>
        <div class="hero-book hero-book-front">
          <div class="hero-cover-top">SHIYE / CAMPUS BOOKS</div>
          <span>旧书<br /><em>新知</em></span>
          <div class="hero-cover-lines"></div>
          <small>翻过一页，遇见新的可能。</small>
        </div>
        <div class="floating-note">
          <AppIcon name="book" :size="19" /><span
            >你的下一本，<br /><strong>也许就在这里。</strong></span
          >
        </div>
        <span class="illustration-caption">A NEW LIFE FOR EVERY BOOK.</span>
      </div>
    </section>

    <div class="value-strip">
      <span><AppIcon name="shield" :size="18" />学校邮箱验证</span
      ><span><AppIcon name="book" :size="18" />一本实物，一条发布</span
      ><span><AppIcon name="chat" :size="18" />预约后沟通，线下交接</span
      ><span class="preview-caption">页面预览 · 以下教材为示例数据</span>
    </div>

    <section id="book-market" class="market-section">
      <div class="section-heading">
        <div>
          <p class="eyebrow">THE CAMPUS BOOKSHELF</p>
          <h2>逛逛校园书架<span>总有一本，刚好需要</span></h2>
        </div>
        <span class="result-total" aria-live="polite">共 {{ total }} 本教材</span>
      </div>
      <div class="filter-panel">
        <form class="search-form" role="search" @submit.prevent="keyword = searchText">
          <AppIcon name="search" :size="20" /><label class="sr-only" for="book-search"
            >搜索教材名称</label
          ><input
            id="book-search"
            v-model="searchText"
            type="search"
            placeholder="搜索教材名称，例如：高等数学"
          /><button class="button button-primary button-small" type="submit">搜索教材</button>
        </form>
        <div class="filter-row">
          <div class="filter-selects">
            <label
              >交易状态<select v-model="status" aria-label="交易状态">
                <option value="">全部状态</option>
                <option value="ON_SALE">在售</option>
                <option value="RESERVED">已预约</option>
              </select></label
            ><label
              >教材成色<select v-model="condition" aria-label="教材成色">
                <option value="">全部成色</option>
                <option v-for="(label, value) in conditionLabels" :key="value" :value="value">
                  {{ label }}
                </option>
              </select></label
            ><button
              type="button"
              class="filter-toggle"
              :aria-expanded="advanced"
              @click="advanced = !advanced"
            >
              <AppIcon name="filter" :size="16" />更多筛选
            </button>
          </div>
          <label class="sort-label"
            >排序<select v-model="sort" aria-label="排序">
              <option value="recent">默认顺序</option>
              <option value="priceAsc">价格从低到高</option>
              <option value="priceDesc">价格从高到低</option>
            </select></label
          >
        </div>
        <div v-if="advanced" class="advanced-filters">
          <label class="field">教材版本<input v-model="edition" placeholder="例如：第七版" /></label
          ><label class="field"
            >适用课程<input v-model="course" placeholder="例如：高等数学" /></label
          ><label class="checkbox-label"
            ><input v-model="includeSupplement" type="checkbox" />包含未填写相关信息的教材</label
          >
        </div>
      </div>
      <div v-if="results.strict.length" class="book-grid">
        <BookCard v-for="item in results.strict" :key="item.book.id" :book="item.book" />
      </div>
      <div v-if="results.supplemental.length" class="supplement-section">
        <div class="supplement-heading">
          <h3>也可以看看</h3>
          <p>这些教材缺少部分筛选信息，请在预约前确认。</p>
        </div>
        <div class="book-grid">
          <BookCard
            v-for="item in results.supplemental"
            :key="item.book.id"
            :book="item.book"
            :missing-fields="item.missing"
          />
        </div>
      </div>
      <div v-if="!total" class="empty-state">
        <span class="empty-icon"><AppIcon name="search" :size="30" /></span>
        <h3>暂时没有找到这本教材</h3>
        <p>试试更简短的书名，或者放宽筛选条件。</p>
        <button class="button button-secondary" type="button" @click="resetFilters">
          清除筛选
        </button>
      </div>
      <p v-else class="end-note"><span></span>好书不止一程，知识从这里接力<span></span></p>
    </section>
  </div>
</template>
