<script setup>
const model = defineModel()
const props = defineProps({
    height: {
        type: String,
        default: '200px'
    },
    width: {
        type: String,
        default: '100%'
    },
    placeholder: String,
    mode: {
        type: String,
        default: 'input' // 'show'
    },
})
const { height, width, mode, placeholder } = toRefs(props)
const emit = defineEmits(['change'])
const length = ref(0)
const texts = ref({})
const htmls = ref({})
function checkBrackets(str) {
    let stack = [];
    for (let i = 0; i < str.length; i++) {
        let char = str[i];
        if (char === '(' || char === '{' || char === '[' || char === '<') {
            stack.push(char);
        } else if (char === ')' || char === '}' || char === ']' || char === '>') {
            let top = stack.pop();
            if ((char === ')' && top !== '(') || (char === '}' && top !== '{') || (char === ']' && top !== '[') || (char === '>' && top !== '<')) {
                return false;
            }
        }
    }
    return stack.length === 0;
}
function filterChain(str) {
    const filterList = [
        {
            filter: /(?!=[\s]|[&nbsp;])?(count\(|date_format\(|find_in_set\()(.*?)(\))(?!=[\s]|[&nbsp;])?/gi,
            replace(str) { return str.replace(this.filter, '<span class="code-sql">$1<span class="code-fun-params">$2</span>$3</span>') }
        },
        {
            filter: /(?<=^|&nbsp;|\s)(select|where|insert|update|delete|create|alter|drop|database|table|from|order|group|by|having|join|into|values|like|between|null|not|and|or|in|bigint|varchar|date|timestamp|union|all|as)(?=\s|&nbsp;|$)/gi,
            replace(str) { return str.replace(this.filter, '<span class="code-sql">$1</span>') }
        },
        {
            filter: /(&lt;.*?&gt;)/g,
            replace(str) { return str.replace(this.filter, '<span class="code-tag">$1</span>') }
        },
        {
            filter: /(&lt;\/.*?&gt;)/g,
            replace(str) { return str.replace(this.filter, '<span class="code-tag">$1</span>') }
        },
        {
            filter: /(#{.*?})/g,
            replace(str) { return str.replace(this.filter, '<span class="code-insert-params">$1</span>') }
        },
    ]
    for (let item of filterList) {
        if (item.filter.test(str)) str = item.replace(str)
    }
    return str
}
const Codeformatting = () => {
    const array = String(model.value ?? '').split("\n");
    let div_id = 0;
    let temp = null;
    function render(temp) {
        texts.value[div_id] = temp
        temp = temp.replace(/&/g, "&amp;")
            .replace(/</g, "&lt;")
            .replace(/>/g, "&gt;")
            .replace(/\n/g, "<br/>")
            .replace(/\s/g, "&nbsp;")
        htmls.value[div_id] = filterChain(temp)
        div_id = div_id + 1
    }

    for (let index = 0; index < array.length; index++) {
        // 初始化当前字符串
        if (temp == null) temp = array[index]
        else temp = temp + '\n' + array[index]
        // 字符串未闭合退出当前循环
        if (!checkBrackets(temp)) continue;
        // 字符串与缓存内容相等退出当前循环
        if (temp === texts.value[div_id]) {
            div_id++
            temp = null
            continue
        }
        render(temp)
        temp = null
    }

    if (temp !== null) render(temp)
    length.value = div_id
}
const sqlInput = ref(null)
const sqlShow = ref(null)
watch(model, () => {
    Codeformatting()
    nextTick(wheelHandler)
})
onMounted(() => {
    Codeformatting()
    wheelHandler()
})

function wheelHandler() {
    if (!sqlInput.value || !sqlShow.value) return
    sqlShow.value.scrollTop = sqlInput.value.scrollTop
    sqlShow.value.scrollLeft = sqlInput.value.scrollLeft
    emit('change', {
        texts: texts.value,
        htmls: htmls.value,
        length: length.value,
        scrollTop: sqlInput.value?.scrollTop || 0,
        scrollLeft: sqlInput.value?.scrollLeft || 0
    })
}
</script>
<template>
    <div class="sql-wrap" :style="{ height, width }">
        <textarea v-show="mode === 'input'" class="sql-input" ref="sqlInput" aria-label="SQL 语句" :placeholder="placeholder" spellcheck="false" wrap="off"
            @scroll="wheelHandler" v-model="model"></textarea>
        <div class="sql-show" :aria-hidden="mode === 'input'" ref="sqlShow">
            <div class='sql-line' v-for="index in length" :key="index" v-html="htmls[index - 1]"></div>
        </div>
    </div>
</template>
<style scoped>
.sql-wrap {
    position: relative;
    max-width: 100%;
    overflow: hidden;
    border: 1px solid var(--shop-line);
    border-radius: 10px;
    background: var(--shop-page);
}
.sql-wrap:focus-within { border-color: var(--shop-accent-strong); }
.sql-wrap .sql-input, .sql-wrap .sql-show {
    box-sizing: border-box;
    margin: 0;
    padding: 12px;
    position: absolute;
    inset: 0;
    width: 100%;
    height: 100%;
    border: 0;
    font: 14px/24px Consolas, monospace;
    white-space: pre;
    overflow: auto;
}
.sql-input {
    z-index: 1;
    resize: none;
    caret-color: var(--shop-ink);
    background: transparent;
    color: transparent;
    outline: 0;
}
.sql-input::placeholder { color: var(--shop-muted); }
.sql-show { color: var(--shop-ink); scrollbar-width: none; }
.sql-line { min-height: 24px; }
.sql-line :deep(.code-tag) { color: #8e4411; }
.sql-line :deep(.code-sql) { color: #006653; }
.sql-line :deep(.code-fun-params) { color: #603b97; }
.sql-line :deep(.code-insert-params) { color: var(--shop-accent-strong); }
</style>
