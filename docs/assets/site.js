(function () {
  var KEY = "qingwen_theme";
  var root = document.documentElement;
  var btn = document.getElementById("themeToggle");
  var labels = { light: "亮", dark: "暗", auto: "自动" };
  var titles = { light: "主题：亮色（点击切换）", dark: "主题：暗色（点击切换）", auto: "主题：跟随系统（点击切换）" };
  var mq = window.matchMedia ? window.matchMedia("(prefers-color-scheme: dark)") : null;

  function preference() {
    try { return localStorage.getItem(KEY) || "light"; } catch (e) { return "light"; }
  }
  function apply(choice) {
    var effective = choice === "auto" ? (mq && mq.matches ? "dark" : "light") : choice;
    root.setAttribute("data-color-mode", effective);
    root.setAttribute("data-theme-choice", choice);
    if (btn) {
      btn.textContent = labels[choice] || labels.light;
      btn.title = titles[choice] || titles.light;
      btn.setAttribute("aria-label", "切换主题，当前" + (labels[choice] || labels.light));
    }
  }
  if (btn) {
    btn.addEventListener("click", function () {
      var next = { light: "dark", dark: "auto", auto: "light" };
      var choice = next[preference()] || "light";
      try { localStorage.setItem(KEY, choice); } catch (e) {}
      apply(choice);
    });
  }
  if (mq && mq.addEventListener) {
    mq.addEventListener("change", function () { if (preference() === "auto") apply("auto"); });
  }
  apply(preference());

  document.querySelectorAll("[data-copy-target]").forEach(function (button) {
    button.addEventListener("click", function () {
      var target = document.getElementById(button.getAttribute("data-copy-target"));
      if (!target) return;
      var text = target.textContent.trim();
      var old = button.textContent;
      function done() {
        button.textContent = "已复制";
        setTimeout(function () { button.textContent = old; }, 1600);
      }
      function fallback() {
        try {
          var ta = document.createElement("textarea");
          ta.value = text;
          ta.style.position = "fixed";
          ta.style.opacity = "0";
          document.body.appendChild(ta);
          ta.select();
          document.execCommand("copy");
          document.body.removeChild(ta);
          done();
        } catch (e) {}
      }
      if (navigator.clipboard && navigator.clipboard.writeText) {
        navigator.clipboard.writeText(text).then(done).catch(fallback);
      } else {
        fallback();
      }
    });
  });

  var year = document.getElementById("year");
  if (year) year.textContent = new Date().getFullYear();
})();
