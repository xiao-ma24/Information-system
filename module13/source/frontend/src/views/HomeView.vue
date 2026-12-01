<script setup>
import { computed } from "vue";
import { session } from '../auth/session.js';
import AppIcon from "../components/AppIcon.vue";
import campus from "../assets/campus.png";

const profile = computed(() => session.user?.profile);
const profileFields = computed(() => [
  { label: "姓名", value: profile.value?.name },
  { label: "学号 / 工号", value: profile.value?.identifier },
  { label: "身份", value: profile.value?.roleName },
  { label: "所属学院", value: profile.value?.department },
  { label: "专业", value: profile.value?.major },
  { label: "联系电话", value: profile.value?.phone },
]);
const systems = [
  { title: "学籍管理", icon: "graduation" },
  { title: "选课管理", icon: "book" },
  { title: "实验室管理", icon: "lab" },
  { title: "科研管理", icon: "research" },
  { title: "图书馆", icon: "library" },
];
</script>

<template>
  <div class="personal-home">

    <section class="personal-banner" aria-labelledby="home-heading">
      <div class="personal-banner-copy">
        <p>求实鼎新，笃行致远</p>
        <h1 id="home-heading">
          {{
            profile?.name ? `${profile.name}，你好` : "欢迎使用研究生管理系统"
          }}
        </h1>
        <span>个人信息与校园服务</span>
      </div>
      <img
        :src="campus"
        class="personal-campus"
        alt=""
        width="1000"
        height="414"
      />
    </section>

    <div class="personal-home-columns">
      <section class="profile-panel" aria-labelledby="profile-heading">
        <div class="personal-section-heading">
          <h2 id="profile-heading">个人信息</h2>
          <AppIcon name="user" :size="19" />
        </div>
        <div class="profile-summary">
          <span class="profile-avatar"><AppIcon name="user" :size="32" /></span>
          <div>
            <h3>{{ profile?.name || "个人资料" }}</h3>
            <p>{{ profile?.department || "北京科技大学" }}</p>
          </div>
        </div>
        <dl class="profile-fields">
          <div v-for="field in profileFields" :key="field.label">
            <dt>{{ field.label }}</dt>
            <dd>{{ field.value || "—" }}</dd>
          </div>
        </dl>
      </section>

      <section class="systems-panel" aria-labelledby="systems-heading">
        <div class="personal-section-heading">
          <h2 id="systems-heading">常用系统</h2>
          <AppIcon name="grid" :size="19" />
        </div>
        <div class="system-entries">
          <button
            v-for="system in systems"
            :key="system.title"
            type="button"
            disabled
            :aria-label="`${system.title}，暂不可用`"
          >
            <span class="system-entry-icon"
              ><AppIcon :name="system.icon" :size="22"
            /></span>
            <span>{{ system.title }}</span>
            <AppIcon name="external" :size="15" class="system-entry-arrow" />
          </button>
        </div>
      </section>
    </div>
  </div>
</template>
