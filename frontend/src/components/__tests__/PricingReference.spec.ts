import { describe, it, expect, vi, afterEach } from 'vitest'
import { mount, flushPromises } from '@vue/test-utils'
import PricingReference from '../PricingReference.vue'
import { getPricing, type PricingResult } from '../../api/listings'
vi.mock('../../api/listings', () => ({ getPricing: vi.fn() }))
const empty: PricingResult = {
  count: 0,
  minimum: null,
  maximum: null,
  average: null,
  items: [],
  page: 1,
  size: 12,
}
afterEach(() => vi.resetAllMocks())
describe('定价参考请求', () => {
  it('未登录错误不冒充暂无参考，重试成功后才展示空结果', async () => {
    vi.mocked(getPricing).mockRejectedValueOnce(new Error('请先登录')).mockResolvedValueOnce(empty)
    const wrapper = mount(PricingReference, { props: { title: '教材', publisher: '出版社' } })
    await wrapper.find('form').trigger('submit')
    await flushPromises()
    expect(wrapper.get('[role="alert"]').text()).toContain('请先登录')
    expect(wrapper.text()).not.toContain('暂无参考教材')
    await wrapper.find('form').trigger('submit')
    await flushPromises()
    expect(wrapper.text()).toContain('暂无参考教材')
    expect(wrapper.find('[role="alert"]').exists()).toBe(false)
    wrapper.unmount()
  })
  it('修改教材信息后忽略旧查询结果', async () => {
    let resolve!: (value: PricingResult) => void
    vi.mocked(getPricing).mockReturnValueOnce(
      new Promise((r) => {
        resolve = r
      }),
    )
    const wrapper = mount(PricingReference, { props: { title: '教材', publisher: '出版社' } })
    await wrapper.find('form').trigger('submit')
    await wrapper.find('input').setValue('另一本教材')
    resolve(empty)
    await flushPromises()
    expect(wrapper.text()).not.toContain('暂无参考教材')
    wrapper.unmount()
  })
})
