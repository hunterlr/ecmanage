# 二开模块文案目录

基于基座二次开发时，不要直接往 `src/i18n/zh-CN.js`、`src/i18n/en-US.js` 里加 key（升级基座会冲突），
改为在本目录新增文件：

```text
src/i18n/modules/
├─ ec.zh-CN.js     # export default { page: { ec: { ... } } }
└─ ec.en-US.js
```

- 文件名必须以 `.zh-CN.js` 或 `.en-US.js` 结尾，前半段是模块名（如 `ec`）。
- 默认导出的对象结构与语言包一致，可以只写自己新增的子树；同名 key 以模块文件为准（可覆盖基座文案，如品牌名）。
- `src/i18n/index.js` 会用 `import.meta.glob` 自动合并，无需改任何共享文件。
- 语言包覆盖检查（`scripts/check-i18n-keys.mjs`）仍以基座的 `zh-CN.js` / `en-US.js` 为准，模块文件自行保证中英成对。
