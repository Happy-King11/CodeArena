<script setup lang="ts">
import { ref, onMounted, onBeforeUnmount, watch } from 'vue'
import * as monaco from 'monaco-editor/esm/vs/editor/editor.api'
import 'monaco-editor/esm/vs/basic-languages/java/java.contribution'
import 'monaco-editor/esm/vs/basic-languages/cpp/cpp.contribution'
import 'monaco-editor/esm/vs/basic-languages/go/go.contribution'
import Worker from 'monaco-editor/esm/vs/editor/editor.worker?worker'
const props = defineProps<{ language: string }>()
const value = defineModel<string>({ required: true })
const root = ref<HTMLDivElement>()
let ed: monaco.editor.IStandaloneCodeEditor
self.MonacoEnvironment = { getWorker: () => new Worker() }
onMounted(() => {
  ed = monaco.editor.create(root.value!, {
    value: value.value,
    language: props.language,
    automaticLayout: true,
    minimap: { enabled: false },
    fontSize: 15,
    lineHeight: 24,
    tabSize: 4,
    scrollBeyondLastLine: false,
    wordWrap: 'on',
    padding: { top: 16 },
    ariaLabel: '代码编辑器',
  })
  ed.onDidChangeModelContent(() => (value.value = ed.getValue()))
})
watch(
  () => props.language,
  (lang) => monaco.editor.setModelLanguage(ed.getModel()!, lang),
)
watch(value, (v) => {
  if (v !== ed.getValue()) ed.setValue(v)
})
onBeforeUnmount(() => {
  const model = ed?.getModel()
  ed?.dispose()
  model?.dispose()
})
</script>
<template><div ref="root" class="editor-box" /></template>
