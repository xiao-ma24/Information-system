<script setup lang="ts">
import { computed } from 'vue'
import {
  NConfigProvider,
  NMessageProvider,
  NDialogProvider,
  NNotificationProvider,
  NGlobalStyle,
  darkTheme,
  type GlobalThemeOverrides,
} from 'naive-ui'
import { RouterView } from 'vue-router'
import { useAppStore } from '@/stores/app'

const appStore = useAppStore()

const fontStack =
  "'Inter', 'PingFang SC', 'Hiragino Sans GB', 'Microsoft YaHei', system-ui, -apple-system, sans-serif"

const lightOverrides: GlobalThemeOverrides = {
  common: {
    primaryColor: '#0D9488',
    primaryColorHover: '#0F766E',
    primaryColorPressed: '#115E59',
    primaryColorSuppl: '#14B8A6',
    borderRadius: '8px',
    borderRadiusSmall: '6px',
    fontFamily: fontStack,
    borderColor: '#E4E4E7',
    bodyColor: '#FAFAFA',
    cardColor: '#FFFFFF',
    modalColor: '#FFFFFF',
    popoverColor: '#FFFFFF',
    tableColor: '#FFFFFF',
  },
  Button: {
    textColorPrimary: '#FFFFFF',
    textColorHoverPrimary: '#FFFFFF',
    textColorPressedPrimary: '#FFFFFF',
    textColorFocusPrimary: '#FFFFFF',
    borderRadiusMedium: '8px',
    borderRadiusLarge: '10px',
    borderRadiusSmall: '6px',
    fontWeight: '500',
  },
  Card: {
    borderRadius: '12px',
    borderColor: '#E4E4E7',
  },
  Input: {
    borderRadius: '8px',
    borderColor: '#E4E4E7',
    borderHover: '1px solid #0D9488',
    borderFocus: '1px solid #0D9488',
    boxShadowFocus: '0 0 0 2px rgba(13, 148, 136, 0.14)',
    fontSizeMedium: '14px',
  },
  Tag: {
    borderRadius: '6px',
  },
  DataTable: {
    borderRadius: '10px',
    borderColor: '#E4E4E7',
    thColor: '#FAFAFA',
    thTextColor: '#52525B',
    thFontWeight: '600',
  },
  Dialog: {
    borderRadius: '12px',
  },
  Drawer: {
    borderRadius: '12px',
  },
  Select: {
    peers: {
      InternalSelection: {
        borderRadius: '8px',
      },
    },
  },
  Menu: {
    borderRadius: '8px',
  },
  Pagination: {
    itemBorderRadius: '6px',
  },
}

const darkOverrides: GlobalThemeOverrides = {
  common: {
    primaryColor: '#14B8A6',
    primaryColorHover: '#2DD4BF',
    primaryColorPressed: '#0D9488',
    primaryColorSuppl: '#14B8A6',
    borderRadius: '8px',
    borderRadiusSmall: '6px',
    fontFamily: fontStack,
    borderColor: '#27272A',
    bodyColor: '#09090B',
    cardColor: '#18181B',
    modalColor: '#18181B',
    popoverColor: '#18181B',
    tableColor: '#18181B',
    inputColor: '#18181B',
  },
  Button: {
    textColorPrimary: '#FFFFFF',
    textColorHoverPrimary: '#FFFFFF',
    textColorPressedPrimary: '#FFFFFF',
    textColorFocusPrimary: '#FFFFFF',
    borderRadiusMedium: '8px',
    borderRadiusLarge: '10px',
    borderRadiusSmall: '6px',
    fontWeight: '500',
  },
  Card: {
    borderRadius: '12px',
    borderColor: '#27272A',
    color: '#18181B',
  },
  Input: {
    borderRadius: '8px',
    borderColor: '#27272A',
    borderHover: '1px solid #14B8A6',
    borderFocus: '1px solid #14B8A6',
    boxShadowFocus: '0 0 0 2px rgba(20, 184, 166, 0.2)',
    fontSizeMedium: '14px',
    color: '#18181B',
  },
  Tag: {
    borderRadius: '6px',
  },
  DataTable: {
    borderRadius: '10px',
    borderColor: '#27272A',
    thColor: '#202024',
    tdColor: '#18181B',
  },
  Dialog: {
    borderRadius: '12px',
    color: '#18181B',
  },
  Drawer: {
    borderRadius: '12px',
    color: '#18181B',
  },
  Select: {
    peers: {
      InternalSelection: {
        borderRadius: '8px',
      },
    },
  },
  Menu: {
    borderRadius: '8px',
    color: '#18181B',
  },
  Pagination: {
    itemBorderRadius: '6px',
  },
}

const themeOverrides = computed(() => (appStore.isDark ? darkOverrides : lightOverrides))
const theme = computed(() => (appStore.isDark ? darkTheme : null))
</script>

<template>
  <NConfigProvider :theme="theme" :theme-overrides="themeOverrides">
    <NGlobalStyle />
    <NMessageProvider>
      <NDialogProvider>
        <NNotificationProvider>
          <RouterView />
        </NNotificationProvider>
      </NDialogProvider>
    </NMessageProvider>
  </NConfigProvider>
</template>
