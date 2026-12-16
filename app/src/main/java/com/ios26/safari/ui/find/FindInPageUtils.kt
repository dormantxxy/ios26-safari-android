package com.ios26.safari.ui.find

/**
 * 页面查找用的 JS 片段。仅做文本节点高亮与滚动，不改动站点逻辑。
 * 结果通过 WebView.evaluateJavascript 的回调返回匹配数量。
 */
internal object FindInPageUtils {

    fun highlightScript(query: String): String {
        val q = escapeJs(query)
        return """
            (function(){
              var q = "$q";
              if (!window.__safariFind) { window.__safariFind = { marks: [], index: -1 }; }
              window.__safariFind.marks.forEach(function(m){
                if (m.parentNode) m.parentNode.replaceChild(document.createTextNode(m.textContent), m);
              });
              window.__safariFind.marks = []; window.__safariFind.index = -1;
              if (!q) return "0";
              var walker = document.createTreeWalker(document.body, NodeFilter.SHOW_TEXT, null, false);
              var nodes = [];
              while (walker.nextNode()) nodes.push(walker.currentNode);
              var needle = q.toLowerCase();
              nodes.forEach(function(node){
                var text = node.nodeValue || '';
                if (!text || text.trim() === '') return;
                var lower = text.toLowerCase();
                if (lower.indexOf(needle) < 0) return;
                var frag = document.createDocumentFragment();
                var last = 0, pos = lower.indexOf(needle);
                while (pos >= 0) {
                  frag.appendChild(document.createTextNode(text.substring(last, pos)));
                  var mark = document.createElement('mark');
                  mark.style.background = '#ffd60a';
                  mark.style.color = '#000000';
                  mark.style.borderRadius = '2px';
                  mark.textContent = text.substring(pos, pos + q.length);
                  frag.appendChild(mark);
                  window.__safariFind.marks.push(mark);
                  last = pos + q.length;
                  pos = lower.indexOf(needle, last);
                }
                frag.appendChild(document.createTextNode(text.substring(last)));
                if (node.parentNode) node.parentNode.replaceChild(frag, node);
              });
              if (window.__safariFind.marks.length > 0) {
                window.__safariFind.index = 0;
                window.__safariFind.marks[0].scrollIntoView({block:'center'});
              }
              return String(window.__safariFind.marks.length);
            })();
        """.trimIndent()
    }

    fun clearScript(): String = """
        (function(){
          if (window.__safariFind) {
            window.__safariFind.marks.forEach(function(m){
              if (m.parentNode) m.parentNode.replaceChild(document.createTextNode(m.textContent), m);
            });
            window.__safariFind.marks = [];
            window.__safariFind.index = -1;
          }
          return '0';
        })();
    """.trimIndent()

    fun scrollToScript(index: Int): String = """
        (function(){
          if (!window.__safariFind || !window.__safariFind.marks.length) return;
          var marks = window.__safariFind.marks;
          var i = ((__INDEX__) % marks.length + marks.length) % marks.length;
          window.__safariFind.index = i;
          marks[i].scrollIntoView({block:'center', behavior:'smooth'});
        })();
    """.trimIndent().replace("__INDEX__", index.toString())

    private fun escapeJs(value: String): String = value
        .replace("\\", "\\\\")
        .replace("\"", "\\\"")
        .replace("'", "\\'")
        .replace("\n", "\\n")
        .replace("\r", "\\r")
}
