<template>
  <div id="tags-view-container" class="tags-view-container">
    <scroll-pane ref="scrollPaneRef" class="tags-view-wrapper" @scroll="handleScroll">
      <span v-for="tag in visitedViews" :key="tag.path" class="tags-view-entry">
      <router-link
        :data-path="tag.path"
        :class="isActive(tag) ? 'active' : ''"
        :to="{ path: tag.path, query: tag.query, fullPath: tag.fullPath }"
        class="tags-view-item"
        @click.middle="!isAffix(tag) ? closeSelectedTag(tag) : ''"
        @contextmenu.prevent="openMenu(tag, $event)"
        @keydown="handleTagKeydown(tag, $event)"
      >
        {{ tag.title }}
      </router-link>
      <button v-if="!isAffix(tag)" type="button" class="tag-close-button" :aria-label="`关闭标签：${tag.title}`" @click="closeSelectedTag(tag)">
        <close class="tag-close-icon" aria-hidden="true" />
      </button>
      </span>
    </scroll-pane>
    <ul v-show="visible" @keydown.esc.stop="closeMenu" :style="{ left: left + 'px', top: top + 'px' }" class="contextmenu">
      <li><button type="button" @click="refreshSelectedTag(selectedTag)"><refresh-right aria-hidden="true" /> 刷新页面</button></li>
      <li v-if="!isAffix(selectedTag)"><button type="button" @click="closeSelectedTag(selectedTag)"><close aria-hidden="true" /> 关闭当前</button></li>
      <li><button type="button" @click="closeOthersTags"><circle-close aria-hidden="true" /> 关闭其他</button></li>
      <li v-if="!isFirstView()"><button type="button" @click="closeLeftTags"><back aria-hidden="true" /> 关闭左侧</button></li>
      <li v-if="!isLastView()"><button type="button" @click="closeRightTags"><right aria-hidden="true" /> 关闭右侧</button></li>
      <li><button type="button" @click="closeAllTags(selectedTag)"><circle-close aria-hidden="true" /> 全部关闭</button></li>
    </ul>
  </div>
</template>

<script setup>
import { Back, Right } from '@element-plus/icons-vue'
import ScrollPane from './ScrollPane'
import { getNormalPath } from '@/utils/neuedu'
import useTagsViewStore from '@/store/modules/tagsView'
import useSettingsStore from '@/store/modules/settings'
import usePermissionStore from '@/store/modules/permission'

const visible = ref(false);
const top = ref(0);
const left = ref(0);
const selectedTag = ref({});
const affixTags = ref([]);
const scrollPaneRef = ref(null);

const { proxy } = getCurrentInstance();
const route = useRoute();
const router = useRouter();

const visitedViews = computed(() => useTagsViewStore().visitedViews);
const routes = computed(() => usePermissionStore().routes);

watch(route, () => {
  addTags()
  moveToCurrentTag()
})
watch(visible, (value) => {
  if (value) {
    document.body.addEventListener('click', closeMenu)
  } else {
    document.body.removeEventListener('click', closeMenu)
  }
})
onMounted(() => {
  initTags()
  addTags()
})
onBeforeUnmount(() => {
  document.body.removeEventListener('click', closeMenu)
})

function isActive(r) {
  return r.path === route.path
}
function isAffix(tag) {
  return tag.meta && tag.meta.affix
}
function isFirstView() {
  try {
    return selectedTag.value.fullPath === visitedViews.value[1].fullPath || selectedTag.value.fullPath === '/index'
  } catch (err) {
    return false
  }
}
function isLastView() {
  try {
    return selectedTag.value.fullPath === visitedViews.value[visitedViews.value.length - 1].fullPath
  } catch (err) {
    return false
  }
}
function filterAffixTags(routes, basePath = '') {
  let tags = []
  routes.forEach(route => {
    if (route.meta && route.meta.affix) {
      const tagPath = getNormalPath(basePath + '/' + route.path)
      tags.push({
        fullPath: tagPath,
        path: tagPath,
        name: route.name,
        meta: { ...route.meta }
      })
    }
    if (route.children) {
      const tempTags = filterAffixTags(route.children, route.path)
      if (tempTags.length >= 1) {
        tags = [...tags, ...tempTags]
      }
    }
  })
  return tags
}
function initTags() {
  const res = filterAffixTags(routes.value);
  affixTags.value = res;
  for (const tag of res) {
    // Must have tag name
    if (tag.name) {
       useTagsViewStore().addVisitedView(tag)
    }
  }
}
function addTags() {
  const { name } = route
  if (name) {
    useTagsViewStore().addView(route)
    if (route.meta.link) {
      useTagsViewStore().addIframeView(route);
    }
  }
  return false
}
function moveToCurrentTag() {
  nextTick(() => {
    for (const r of visitedViews.value) {
      if (r.path === route.path) {
        scrollPaneRef.value.moveToTarget(r);
        // when query is different then update
        if (r.fullPath !== route.fullPath) {
          useTagsViewStore().updateVisitedView(route)
        }
      }
    }
  })
}
function refreshSelectedTag(view) {
  proxy.$tab.refreshPage(view);
  if (route.meta.link) {
    useTagsViewStore().delIframeView(route);
  }
}
function closeSelectedTag(view) {
  proxy.$tab.closePage(view).then(({ visitedViews }) => {
    if (isActive(view)) {
      toLastView(visitedViews, view)
    }
  })
}
function closeRightTags() {
  proxy.$tab.closeRightPage(selectedTag.value).then(visitedViews => {
    if (!visitedViews.find(i => i.fullPath === route.fullPath)) {
      toLastView(visitedViews)
    }
  })
}
function closeLeftTags() {
  proxy.$tab.closeLeftPage(selectedTag.value).then(visitedViews => {
    if (!visitedViews.find(i => i.fullPath === route.fullPath)) {
      toLastView(visitedViews)
    }
  })
}
function closeOthersTags() {
  router.push(selectedTag.value).catch(() => { });
  proxy.$tab.closeOtherPage(selectedTag.value).then(() => {
    moveToCurrentTag()
  })
}
function closeAllTags(view) {
  proxy.$tab.closeAllPage().then(({ visitedViews }) => {
    if (affixTags.value.some(tag => tag.path === route.path)) {
      return
    }
    toLastView(visitedViews, view)
  })
}
function toLastView(visitedViews, view) {
  const latestView = visitedViews.slice(-1)[0]
  if (latestView) {
    router.push(latestView.fullPath)
  } else {
    // now the default is to redirect to the home page if there is no tags-view,
    // you can adjust it according to your needs.
    if (view.name === 'Dashboard') {
      // to reload home page
      router.replace({ path: '/redirect' + view.fullPath })
    } else {
      router.push('/')
    }
  }
}
function openMenu(tag, e) {
  selectedTag.value = tag
  visible.value = true
  nextTick(() => {
    const menu = proxy.$el.querySelector('.contextmenu')
    left.value = Math.max(6, Math.min(e.clientX, window.innerWidth - menu.offsetWidth - 6))
    top.value = Math.max(6, Math.min(e.clientY, window.innerHeight - menu.offsetHeight - 6))
    menu.querySelector('button')?.focus({ preventScroll: true })
  })
}
function handleTagKeydown(tag, event) {
  if ((event.shiftKey && event.key === 'F10') || event.key === 'ContextMenu') {
    event.preventDefault()
    const rect = event.currentTarget.getBoundingClientRect()
    openMenu(tag, { clientX: rect.right, clientY: rect.bottom })
  }
}
function closeMenu() {
  visible.value = false
}
function handleScroll() {
  closeMenu()
}
</script>

<style scoped>
.tags-view-container { height: var(--platform-tabs); background: white; border-bottom: 1px solid var(--shop-line); }
.tags-view-entry { display: inline-flex; align-items: center; position: relative; margin: 4px 0 0 5px; }
.tags-view-entry:first-of-type { margin-left: 16px; }
.tags-view-entry:last-of-type { margin-right: 16px; }
.tags-view-item {
  max-width: 220px;
  height: 30px;
  padding: 0 30px 0 12px;
  border-radius: 8px;
  overflow: hidden;
  text-overflow: ellipsis;
  line-height: 30px;
  font-size: 13px;
  color: var(--shop-muted);
  transition: color .18s, background-color .18s;
}
.tags-view-item:only-child { padding-right: 12px; }
.tags-view-item:hover { background: var(--shop-page); color: var(--shop-ink); }
.tags-view-item.active { background: var(--shop-accent-soft); color: var(--shop-accent-strong); font-weight: 600; }
.tag-close-button, .contextmenu button { display: inline-flex; border: 0; background: transparent; cursor: pointer; align-items: center; }
.tag-close-button { position: absolute; right: 4px; width: 21px; height: 21px; padding: 4px; color: var(--shop-muted); border-radius: 6px; }
.tag-close-button:hover { background: var(--shop-accent-line); color: var(--shop-accent-strong); }
.contextmenu {
  position: fixed;
  z-index: 3000;
  padding: 6px;
  margin: 0;
  background: white;
  border: 1px solid var(--shop-line);
  border-radius: 12px;
  list-style: none;
  box-shadow: 0 12px 38px #11275224;
  max-height: calc(100dvh - 12px);
  overflow: auto;
}
.contextmenu button { color: var(--shop-ink); width: 100%; padding: 10px 14px; gap: 10px; font-size: 13px; border-radius: 7px; }
.contextmenu button:hover, .contextmenu button:focus-visible { color: var(--shop-accent); background: var(--shop-accent-soft); outline-offset: -2px; }
.contextmenu svg { width: 15px; height: 15px; }
</style>
