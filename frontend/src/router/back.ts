import type { RouteLocationRaw, Router } from 'vue-router'

export function returnToPreviousPage(router: Router, fallback: RouteLocationRaw) {
  const previous = router.options.history.state.back
  if (
    typeof previous === 'string' &&
    previous.startsWith('/') &&
    !previous.startsWith('//') &&
    previous !== router.currentRoute.value.fullPath
  ) {
    router.back()
    return
  }
  return router.replace(fallback)
}
