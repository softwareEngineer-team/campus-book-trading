<script setup lang="ts">
import { ref, watch, computed, onUnmounted } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import AppIcon from '../components/AppIcon.vue'
import BookCard from '../components/BookCard.vue'
import { conditionLabels } from '../data/demo'
import { searchListings, type SearchResult } from '../api/listings'
const route = useRoute()
const router = useRouter()
const queryText = (key: string, fallback = '') =>
  typeof route.query[key] === 'string' ? String(route.query[key]) : fallback
const queryPage = (key: string) => {
  const value = Number(queryText(key, '1'))
  return Number.isInteger(value) && value > 0 && value <= 1000000 ? value : 1
}
const searchText = ref(queryText('q')),
  keyword = ref(queryText('q')),
  status = ref(queryText('status')),
  condition = ref(queryText('condition')),
  sort = ref(queryText('sort', 'recent')),
  edition = ref(queryText('edition')),
  course = ref(queryText('course')),
  major = ref(queryText('major')),
  minPrice = ref(queryText('minPrice')),
  maxPrice = ref(queryText('maxPrice'))
const advanced = ref(
    Boolean(edition.value || course.value || major.value || minPrice.value || maxPrice.value),
  ),
  includeSupplement = ref(queryText('includeSupplement', 'true') !== 'false'),
  page = ref(queryPage('page')),
  supplementPage = ref(queryPage('supplementPage')),
  loading = ref(false),
  error = ref('')
const data = ref<SearchResult | null>(null)
const results = computed(() => ({
  strict: (data.value?.strict.items ?? []).map((book) => ({ book })),
  supplemental: (data.value?.supplemental.items ?? []).map((book) => ({
    book,
    missing: book.missingFields ?? [],
  })),
}))
const total = computed(
  () => (data.value?.strict.total ?? 0) + (data.value?.supplemental.total ?? 0),
)
let request = 0,
  timer: ReturnType<typeof setTimeout> | undefined
async function load() {
  const current = ++request
  loading.value = true
  error.value = ''
  const params = new URLSearchParams({
    q: keyword.value,
    status: status.value,
    condition: condition.value,
    sort: sort.value,
    edition: edition.value,
    course: course.value,
    major: major.value,
    minPrice: minPrice.value,
    maxPrice: maxPrice.value,
    includeSupplement: String(includeSupplement.value),
    page: String(page.value),
    supplementPage: String(supplementPage.value),
    size: '12',
  })
  const query = Object.fromEntries(
    [...params].filter(
      ([key, value]) =>
        value !== '' &&
        key !== 'size' &&
        !(key === 'sort' && value === 'recent') &&
        !(key === 'includeSupplement' && value === 'true') &&
        !(['page', 'supplementPage'].includes(key) && value === '1'),
    ),
  )
  void router.replace({ query })
  try {
    const result = await searchListings(params)
    if (current === request) data.value = result
  } catch (e) {
    if (current === request) {
      data.value = null
      error.value = e instanceof Error ? e.message : '查询失败'
    }
  } finally {
    if (current === request) loading.value = false
  }
}
watch(
  [keyword, status, condition, sort, edition, course, major, minPrice, maxPrice, includeSupplement],
  () => {
    page.value = 1
    supplementPage.value = 1
    ++request
    loading.value = true
    clearTimeout(timer)
    timer = setTimeout(load, 250)
  },
)
watch([page, supplementPage], () => {
  clearTimeout(timer)
  void load()
})
function resetFilters() {
  searchText.value =
    keyword.value =
    status.value =
    condition.value =
    edition.value =
    course.value =
    major.value =
    minPrice.value =
    maxPrice.value =
      ''
  sort.value = 'recent'
  includeSupplement.value = true
  page.value = supplementPage.value = 1
  void load()
}
onUnmounted(() => {
  ++request
  clearTimeout(timer)
})
void load()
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
      ><RouterLink to="/pricing-reference">查看定价参考</RouterLink>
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
          ><label class="field">适用专业<input v-model="major" /></label
          ><label class="field"
            >最低价格<input v-model="minPrice" type="number" min="0" step="0.01" /></label
          ><label class="field"
            >最高价格<input v-model="maxPrice" type="number" min="0" step="0.01" /></label
          ><label class="checkbox-label"
            ><input v-model="includeSupplement" type="checkbox" />包含未填写相关信息的教材</label
          >
        </div>
      </div>
      <p v-if="loading" role="status">正在加载教材…</p>
      <div v-if="error" class="notice notice-error" role="alert">
        {{ error }} <button @click="load">重试</button>
      </div>
      <div class="results-toolbar">
        <h3>筛选结果</h3>
        <button class="button button-secondary button-small" @click="resetFilters">清除筛选</button>
      </div>
      <h3 class="results-heading" v-if="!loading && !error && results.strict.length">
        符合筛选条件
      </h3>
      <p v-if="!loading && !error && !results.strict.length && results.supplemental.length">
        没有完全符合筛选条件的教材，以下教材需进一步确认缺失信息。
      </p>
      <div v-if="!loading && !error && results.strict.length" class="book-grid">
        <BookCard v-for="item in results.strict" :key="item.book.id" :book="item.book" />
      </div>
      <div v-if="!loading && !error && results.supplemental.length" class="supplement-section">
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
      <div v-if="!loading && !error && !total" class="empty-state">
        <span class="empty-icon"><AppIcon name="search" :size="30" /></span>
        <h3>暂时没有找到这本教材</h3>
        <p>试试更简短的书名，或者放宽筛选条件。</p>
        <button class="button button-secondary" type="button" @click="resetFilters">
          清除筛选
        </button>
      </div>
      <nav
        v-if="
          data && !loading && !error && (data.strict.total > 12 || data.supplemental.total > 12)
        "
        aria-label="教材分页"
        class="pagination"
      >
        <button class="button button-secondary button-small" :disabled="page <= 1" @click="page--">
          严格匹配上一页</button
        ><span>第 {{ page }} 页 / {{ data.strict.total }} 本</span
        ><button
          class="button button-secondary button-small"
          :disabled="page * 12 >= data.strict.total"
          @click="page++"
        >
          下一页
        </button>
        <template v-if="includeSupplement && data.supplemental.total"
          ><button
            class="button button-secondary button-small"
            :disabled="supplementPage <= 1"
            @click="supplementPage--"
          >
            补充结果上一页</button
          ><span>第 {{ supplementPage }} 页 / {{ data.supplemental.total }} 本</span
          ><button
            class="button button-secondary button-small"
            :disabled="supplementPage * 12 >= data.supplemental.total"
            @click="supplementPage++"
          >
            下一页
          </button></template
        >
      </nav>
      <p v-if="!loading && !error && total" class="end-note">
        <span></span>好书不止一程，知识从这里接力<span></span>
      </p>
    </section>
  </div>
</template>
