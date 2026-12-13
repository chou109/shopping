<template>
  <a :href="url" target="_blank" rel="noopener noreferrer" aria-label="打开项目使用文档">
    <svg-icon icon-class="question" aria-hidden="true" />
  </a>
</template>

<script setup>
const url = 'https://github.com/chou109/shopping#readme';
</script>
