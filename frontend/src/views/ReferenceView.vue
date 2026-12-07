<script setup lang="ts">
import { ref } from 'vue'
import AppIcon from '../components/AppIcon.vue'
import BookCard from '../components/BookCard.vue'
import EmptyState from '../components/EmptyState.vue'
import StatusBadge from '../components/StatusBadge.vue'
import { demoBooks } from '../data/demo'

const selected = ref('全部')
const palette = [
  { name: '品牌主色', hex: '#315A49', variable: '--color-primary' },
  { name: '页面背景', hex: '#F8F7F3', variable: '--color-background' },
  { name: '卡片背景', hex: '#FFFFFF', variable: '--color-surface' },
  { name: '正文颜色', hex: '#25382F', variable: '--color-text' },
  { name: '次要文字', hex: '#788079', variable: '--color-muted' },
  { name: '边框颜色', hex: '#E4E7DF', variable: '--color-border' },
]
</script>

<template>
  <div class="container interior-page reference-page">
    <div class="page-heading">
      <p class="eyebrow">SHIYE / DESIGN REFERENCE</p>
      <h1>共同的书架，同一种语言。</h1>
      <p>团队页面参考。新页面沿用这里的颜色、间距和组件，保持一致的使用体验。</p>
    </div>
    <section class="surface reference-section">
      <div class="reference-heading">
        <span>01</span>
        <div>
          <h2>颜色与排版</h2>
          <p>暖白为底，墨绿为主色；颜色通过全局CSS变量复用。</p>
        </div>
      </div>
      <div class="palette-grid">
        <div v-for="color in palette" :key="color.hex" class="palette-item">
          <span :style="{ background: color.hex }"></span><strong>{{ color.name }}</strong
          ><small>{{ color.hex }}</small
          ><code>{{ color.variable }}</code>
        </div>
      </div>
      <div class="type-sample">
        <h2>让教材，继续被需要。</h2>
        <p>页面标题保持简洁，正文清楚表达；辅助信息使用次要文字色。</p>
        <small>正文14～15px · 卡片圆角16px · 常规间距8 / 16 / 24 / 32px</small>
      </div>
    </section>
    <section class="surface reference-section">
      <div class="reference-heading">
        <span>02</span>
        <div>
          <h2>按钮与状态</h2>
          <p>主按钮用于主要动作；次按钮用于返回、筛选等辅助动作。</p>
        </div>
      </div>
      <div class="component-row">
        <button class="button button-primary" type="button">
          主要按钮<AppIcon name="arrow" :size="17" /></button
        ><button class="button button-secondary" type="button">次要按钮</button
        ><button class="button button-primary" disabled type="button">暂不可用</button>
      </div>
      <div class="component-row">
        <StatusBadge tone="green">在售 / 已完成</StatusBadge
        ><StatusBadge tone="amber">已预约 / 待处理</StatusBadge
        ><StatusBadge>已下架 / 已取消</StatusBadge><StatusBadge tone="red">操作失败</StatusBadge>
      </div>
      <div class="tabs">
        <button
          v-for="tab in ['全部', '在售', '已预约']"
          :key="tab"
          type="button"
          :class="{ active: selected === tab }"
          :aria-pressed="selected === tab"
          @click="selected = tab"
        >
          {{ tab }}
        </button>
      </div>
    </section>
    <section class="surface reference-section">
      <div class="reference-heading">
        <span>03</span>
        <div>
          <h2>表单与反馈</h2>
          <p>标签置于输入框上方，错误原因显示在相关字段附近。</p>
        </div>
      </div>
      <div class="form-grid">
        <label class="field"
          >教材名称 *<input placeholder="请输入教材名称" /><small>必填，最多100个字符</small></label
        ><label class="field"
          >教材成色<select>
            <option>轻微使用</option>
            <option>几乎全新</option>
          </select></label
        ><label class="field"
          >错误状态示例<input
            class="input-error"
            aria-invalid="true"
            aria-describedby="reference-error"
            value="-5"
            readonly
          /><small id="reference-error" class="field-error">价格不能小于0元</small></label
        ><label class="field">不可用状态<input value="等待处理完成" disabled /></label>
      </div>
      <div class="notice">
        <AppIcon name="info" :size="18" /><span>说明信息用温和底色，避免打断正常浏览。</span>
      </div>
      <div class="notice notice-error">
        <AppIcon name="info" :size="18" /><span>操作未成功，请检查输入后重试。</span>
      </div>
    </section>
    <section class="reference-section">
      <div class="reference-heading">
        <span>04</span>
        <div>
          <h2>教材卡片与空状态</h2>
          <p>复用BookCard、StatusBadge和EmptyState，不在各页面重复实现。</p>
        </div>
      </div>
      <div class="reference-examples">
        <BookCard v-if="demoBooks[0]" :book="demoBooks[0]" />
        <div class="surface">
          <EmptyState title="这里还没有教材" description="发布一本闲置教材，让它遇见下一位读者。" />
        </div>
      </div>
    </section>
  </div>
</template>
