/**
 * 商城描述安全渲染（只认换行标签，其余一律转义）。
 *
 * 背景：应用说明来自云端 apps.json（外源数据），直接 v-html 渲染等于把
 * <script> / onerror 送进带 ToolboxBridge 的 WebView。这里做白名单式处理：
 *   - 只把 <br> / <br/> / <br /> 当作换行
 *   - 其余 & < > " ' 全部转义成实体
 *   - 换行统一转成 <br>
 * 另外保留原来的排版归一：历史文案有 <br>、\n、一行到底三种写法，
 * 真实换行与 <br> 都算分行，最多保留一个空行分段，行尾空白去掉。
 */
export function safeHtml(src) {
  if (src === null || src === undefined) return '';
  return String(src)
    .replace(/\r\n?/g, '\n')
    .replace(/<br\s*\/?>/gi, '\n')
    .replace(/[ \t]+$/gm, '')
    .replace(/\n{3,}/g, '\n\n')
    .split('\n')
    .map(line => line.trim())
    .join('\n')
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&#39;')
    .replace(/\n/g, '<br>');
}

export default safeHtml;
