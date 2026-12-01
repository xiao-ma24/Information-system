import { QueryClient, type VueQueryPluginOptions } from '@tanstack/vue-query'

export const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      staleTime: 5 * 60 * 1000,
      refetchOnWindowFocus: false,
      retry: 1,
    },
  },
})

export const vueQueryOptions: VueQueryPluginOptions = {
  queryClient,
}

export function clearNotificationQueryCache() {
  void queryClient.cancelQueries({ queryKey: ['notifications'] })
  queryClient.removeQueries({ queryKey: ['notifications'] })
}
