/**
 * 商城应用说明的换行归一化。
 *
 * 详情页用 v-html 渲染说明，浏览器会把裸 \n 当普通空格压掉，
 * 只有 <br> 才会真的换行。历史上文案有 <br>、\n、一行到底三种写法，
 * 统一在这里归一：真实换行与 <br> 都算分行，最多保留一个空行分段，
 * 输出一律用 <br> 交给 v-html。
 */
export function formatStoreDesc(raw) {
  if (!raw) return '';
  return String(raw)
    .replace(/\r\n?/g, '\n')
    .replace(/<br\s*\/?>/gi, '\n')
    .replace(/[ \t]+$/gm, '')
    .replace(/\n{3,}/g, '\n\n')
    .split('\n')
    .map(line => line.trim())
    .join('\n')
    .replace(/\n/g, '<br>');
}
