import { flushPromises, mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { createMemoryHistory, createRouter } from 'vue-router'
import { afterEach, beforeEach, expect, it, vi } from 'vitest'
import { useAuthStore } from '../stores/auth'
import BookDetailView from '../views/BookDetailView.vue'
import ReservationsView from '../views/ReservationsView.vue'

const fetchMock = vi.fn<typeof fetch>()
const csrf = { headerName: 'X-XSRF-TOKEN', token: 'test' }
const book = {
  id: 5,
  title: '数据结构',
  sellerId: 2,
  seller: '小李',
  price: 12,
  status: 'ON_SALE',
  condition: 'NEAR_NEW',
}
const row = {
  ...book,
  id: 9,
  listingId: 5,
  buyerId: 1,
  buyer: '小陈',
  status: 'PENDING',
  createdAt: '2026-12-17T08:00:00Z',
}

function reply(data: unknown, status = 200) {
  fetchMock.mockResolvedValueOnce(
    Response.json(
      {
        code: status === 200 ? 'OK' : 'STATE_CONFLICT',
        message: '预约已变更',
        data,
        requestId: null,
      },
      { status },
    ),
  )
}

async function render(path: string, id: number) {
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/listings/:id', component: BookDetailView },
      { path: '/me/reservations', name: 'my-reservations', component: ReservationsView },
      { path: '/reservations/:id', name: 'reservation-detail', component: ReservationsView },
    ],
  })
  await router.push(path)
  useAuthStore().user = { id, username: '测试用户', role: 'STUDENT', status: 'NORMAL' }
  const view = mount(path.startsWith('/listings') ? BookDetailView : ReservationsView, {
    global: { plugins: [router], stubs: { BookCover: true } },
  })
  await flushPromises()
  return view
}

beforeEach(() => {
  setActivePinia(createPinia())
  vi.stubGlobal('fetch', fetchMock)
  vi.stubGlobal('confirm', () => true)
})
afterEach(() => {
  vi.unstubAllGlobals()
  fetchMock.mockReset()
})

it('申请成功后提供预约详情入口', async () => {
  reply(book)
  const view = await render('/listings/5', 1)
  reply(csrf)
  reply(row)
  await view.get('button').trigger('click')
  await flushPromises()
  expect(fetchMock.mock.calls[2]?.[0]).toBe('/api/v1/listings/5/reservations')
  expect(view.get('a[href="/reservations/9"]').text()).toContain('已申请')
})

it('不能申请自己的教材', async () => {
  reply(book)
  const view = await render('/listings/5', 2)
  expect(view.get('button').attributes('disabled')).toBeDefined()
})

it('卖家拒绝后刷新列表', async () => {
  reply({ items: [row], total: 1 })
  const view = await render('/me/reservations?role=SELLER', 2)
  expect(view.get('article button').text()).toBe('拒绝预约')
  const rejected = { ...row, status: 'REJECTED' }
  reply(csrf)
  reply(rejected)
  reply({ items: [rejected], total: 1 })
  await view.get('article button').trigger('click')
  await flushPromises()
  expect(fetchMock.mock.calls[2]?.[0]).toBe('/api/v1/reservations/9/reject')
  expect(view.get('article').text()).toContain('已拒绝')
  expect(view.find('article button').exists()).toBe(false)
})

it('买家取消发生冲突时显示原因并刷新详情', async () => {
  reply(row)
  const view = await render('/reservations/9', 1)
  expect(view.get('article button').text()).toBe('取消预约')
  reply(csrf)
  reply(null, 409)
  reply({ ...row, status: 'CANCELLED', cancelReason: '卖家已下架教材' })
  await view.get('article button').trigger('click')
  await flushPromises()
  expect(fetchMock.mock.calls[2]?.[0]).toBe('/api/v1/reservations/9/cancel')
  expect(view.text()).toContain('预约已变更')
  expect(view.text()).toContain('卖家已下架教材')
})
