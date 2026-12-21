import { mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import SchoolEmailInput from '../components/SchoolEmailInput.vue'
import { useAuthStore } from '../stores/auth'
import router, { loginDestination } from '../router'

const student = { id: 1, username: '读者', role: 'STUDENT', status: 'NORMAL' }
const csrf = { headerName: 'X-XSRF-TOKEN', token: 'test-only' }
const fetchMock = vi.fn<typeof fetch>()

function reply(data: unknown, status = 200, code = 'OK') {
  fetchMock.mockResolvedValueOnce(
    Response.json({ code, message: code, data, requestId: 'test-request' }, { status }),
  )
}

beforeEach(() => {
  setActivePinia(createPinia())
  vi.stubGlobal('fetch', fetchMock)
})

afterEach(() => {
  vi.unstubAllGlobals()
  fetchMock.mockReset()
})

describe('学校邮箱输入', () => {
  it('支持 Tab 补全部分域名和点击补全，不影响反向切换焦点', async () => {
    const field = mount(SchoolEmailInput, { props: { modelValue: '1234567@to' } })
    const input = field.get('input')
    await input.trigger('focus')
    expect(field.get('.email-suggestion').text()).toBe('ngji.edu.cn')
    expect(input.element.value).toBe('1234567@to')
    await input.trigger('keydown', { key: 'Tab', shiftKey: true })
    expect(field.emitted('update:modelValue')).toBeUndefined()
    await input.trigger('keydown', { key: 'Tab' })
    expect(field.emitted('update:modelValue')?.[0]).toEqual(['1234567@tongji.edu.cn'])
    await field.setProps({ modelValue: 'reader' })
    expect(field.get('.email-suggestion').text()).toBe('@tongji.edu.cn')
    await field.get('button').trigger('click')
    expect(field.emitted('update:modelValue')?.[1]).toEqual(['reader@tongji.edu.cn'])
  })

  it.each(['', '123@tongji.edu.cn', '123@example.net', 'name@@'])('不改写 %s', async (value) => {
    const field = mount(SchoolEmailInput, { props: { modelValue: value } })
    const input = field.get('input')
    await input.trigger('focus')
    await input.trigger('keydown', { key: 'Tab' })
    expect(field.find('button').exists()).toBe(false)
    expect(field.emitted('update:modelValue')).toBeUndefined()
  })
})

describe('登录与会话', () => {
  it('每次写请求都获取新 CSRF，登录后恢复当前用户，退出清空用户', async () => {
    const auth = useAuthStore()
    reply(csrf)
    reply(student)
    await auth.login(' 123@tongji.edu.cn ', 'test only')
    expect(auth.user).toEqual(student)
    expect(fetchMock.mock.calls[1]).toEqual([
      '/api/v1/auth/login',
      expect.objectContaining({
        method: 'POST',
        credentials: 'same-origin',
        body: JSON.stringify({ email: '123@tongji.edu.cn', password: 'test only' }),

      }),
    ])
    expect(new Headers(fetchMock.mock.calls[1]?.[1]?.headers).get('X-XSRF-TOKEN')).toBe(csrf.token)
    reply(student)
    await auth.restore()
    reply({ ...csrf, token: 'next' })
    reply(null)
    await auth.logout()
    expect(auth.user).toBeNull()
    expect(fetchMock.mock.calls.map(([path]) => path)).toEqual([
      '/api/v1/auth/csrf',
      '/api/v1/auth/login',
      '/api/v1/auth/me',
      '/api/v1/auth/csrf',
      '/api/v1/auth/logout',
    ])
    expect(new Headers(fetchMock.mock.calls[4]?.[1]?.headers).get('X-XSRF-TOKEN')).toBe('next')
  })

  it('退出失败保留用户并展示错误，会话失效后清除用户', async () => {
    const auth = useAuthStore()
    reply(student)
    await auth.restore()
    reply(null, 503, 'DATABASE_UNAVAILABLE')
    await auth.logout()
    expect(auth.user).toEqual(student)
    expect(auth.notice).toBe('DATABASE_UNAVAILABLE')
    reply(null, 401, 'UNAUTHENTICATED')
    await auth.restore()
    expect(auth.user).toBeNull()
    expect(auth.notice).toContain('失效')
  })

  it('访客访问发布页时保留原路径，登录后允许返回', async () => {
    const path = '/publish?from=explore'
    reply(null, 401, 'UNAUTHENTICATED')
    await router.push(path)
    expect(router.currentRoute.value.name).toBe('login')
    expect(router.currentRoute.value.query.redirect).toBe(path)
    reply(student)
    await router.replace(loginDestination(router.currentRoute.value.query.redirect))
    expect(router.currentRoute.value.fullPath).toBe(path)
  })

  it('仅允许返回站内受保护页面和教材详情', () => {
    expect(loginDestination('/listings/3?from=home')).toBe('/listings/3?from=home')
    for (const url of [
      '//example.org',
      'https://example.org',
      '/login',
      '/unknown',
      ['/publish'],
    ]) {
      expect(loginDestination(url)).toBe('/')
    }
  })
})
