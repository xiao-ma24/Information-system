<script setup lang="ts">
</script>

<template>
  <div class="blank-root">
    <!-- Subtle Precision Teal & Clean SaaS Geometric Background -->
    <svg
      class="blank-bg"
      xmlns="http://www.w3.org/2000/svg"
      viewBox="0 0 1440 900"
      preserveAspectRatio="xMidYMid slice"
      aria-hidden="true"
    >
      <defs>
        <pattern id="saas-grid-bg" width="48" height="48" patternUnits="userSpaceOnUse">
          <path d="M 48 0 L 0 0 0 48" fill="none" stroke="var(--nb-svg-stroke)" stroke-opacity="0.06" stroke-width="1" />
        </pattern>
        <radialGradient id="teal-aura-1" cx="18%" cy="16%" r="48%">
          <stop offset="0%" stop-color="#14B8A6" stop-opacity="0.12" />
          <stop offset="100%" stop-color="#14B8A6" stop-opacity="0" />
        </radialGradient>
        <radialGradient id="sky-aura-2" cx="84%" cy="82%" r="45%">
          <stop offset="0%" stop-color="#0284C7" stop-opacity="0.09" />
          <stop offset="100%" stop-color="#0284C7" stop-opacity="0" />
        </radialGradient>
      </defs>

      <rect width="100%" height="100%" fill="var(--nb-background)" />
      <rect width="100%" height="100%" fill="url(#teal-aura-1)" />
      <rect width="100%" height="100%" fill="url(#sky-aura-2)" />
      <rect width="100%" height="100%" fill="url(#saas-grid-bg)" />

      <g stroke="#0D9488" stroke-opacity="0.12" stroke-width="1.2" fill="none">
        <circle cx="200" cy="190" r="120" />
        <circle cx="200" cy="190" r="175" stroke-dasharray="4 6" />
        <circle cx="1240" cy="700" r="140" />
        <circle cx="1240" cy="700" r="205" stroke-dasharray="4 6" />
      </g>
    </svg>

    <div class="blank-content">
      <RouterView v-slot="{ Component: viewComponent }">
        <transition name="zoom-fade" mode="out-in">
          <component :is="viewComponent" />
        </transition>
      </RouterView>
    </div>
  </div>
</template>

<style scoped>
.blank-root {
  position: relative;
  min-height: 100vh;
  overflow: hidden;
  background-color: var(--nb-background);
}

.blank-bg {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  z-index: 0;
}

.blank-content {
  position: relative;
  z-index: 1;
  display: flex;
  align-items: center;
  justify-content: center;
  min-height: 100vh;
  padding: 1rem;
  background: transparent !important;
  overflow: hidden;
}

.zoom-fade-enter-active,
.zoom-fade-leave-active {
  transition: opacity 0.25s ease, transform 0.25s ease;
}
.zoom-fade-enter-from {
  opacity: 0;
  transform: scale(0.98) translateY(6px);
}
.zoom-fade-leave-to {
  opacity: 0;
  transform: scale(0.99) translateY(-6px);
}
</style>
