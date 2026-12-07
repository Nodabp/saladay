// Saladay back office: small progressive enhancements (pages work without JS).
(function () {
  // Confirm dialogs: <form data-confirm="...">
  document.addEventListener('submit', function (e) {
    var form = e.target;
    var message = form.getAttribute('data-confirm');
    if (message && !window.confirm(message)) {
      e.preventDefault();
      return;
    }
    // Prevent double submits (refunds, completes).
    var buttons = form.querySelectorAll('button[type=submit], button:not([type])');
    setTimeout(function () { buttons.forEach(function (b) { b.disabled = true; }); }, 0);
  });

  // Image preview: <input type=file data-preview="#id">
  document.querySelectorAll('input[type=file][data-preview]').forEach(function (input) {
    input.addEventListener('change', function () {
      var target = document.querySelector(input.getAttribute('data-preview'));
      if (!target || !input.files || !input.files[0]) return;
      var url = URL.createObjectURL(input.files[0]);
      target.innerHTML = '';
      var img = document.createElement('img');
      img.src = url;
      img.alt = '새 이미지 미리보기';
      target.appendChild(img);
    });
  });

  // New paid orders (Server-Sent Events): toast + short beep on every page, reload on the dashboard.
  var toast = document.getElementById('toast');
  var eventsUrl = document.body.getAttribute('data-events');
  var audio = null;
  function beep() {
    try {
      audio = audio || new (window.AudioContext || window.webkitAudioContext)();
      var osc = audio.createOscillator();
      var gain = audio.createGain();
      osc.frequency.value = 880;
      gain.gain.setValueAtTime(0.15, audio.currentTime);
      gain.gain.exponentialRampToValueAtTime(0.001, audio.currentTime + 0.5);
      osc.connect(gain); gain.connect(audio.destination);
      osc.start(); osc.stop(audio.currentTime + 0.5);
    } catch (e) { /* audio blocked until the page was clicked once */ }
  }
  function showToast(text, href) {
    if (!toast) return;
    toast.innerHTML = '';
    var a = document.createElement('a');
    a.href = href; a.textContent = text;
    toast.appendChild(a);
    toast.hidden = false;
    clearTimeout(showToast.timer);
    showToast.timer = setTimeout(function () { toast.hidden = true; }, 8000);
  }
  if (eventsUrl && window.EventSource) {
    var source = new EventSource(eventsUrl);
    source.addEventListener('order-paid', function (e) {
      var o = JSON.parse(e.data);
      beep();
      showToast('새 주문 ' + o.pickupNumber + '번 · ' + o.orderName + ' · ' + Number(o.payableAmount).toLocaleString('ko-KR') + '원',
        '/admin/orders/' + o.orderId);
      if (document.body.getAttribute('data-refresh')) {
        var el = document.activeElement;
        var typing = el && (el.tagName === 'INPUT' || el.tagName === 'TEXTAREA' || el.tagName === 'SELECT');
        if (!typing) setTimeout(function () { window.location.reload(); }, 1500);
      }
    });
    window.addEventListener('beforeunload', function () { source.close(); });
  }

  // Auto refresh: <body data-refresh="30"> unless the user is typing.
  var refresh = parseInt(document.body.getAttribute('data-refresh') || '0', 10);
  if (refresh > 0) {
    setInterval(function () {
      var el = document.activeElement;
      var typing = el && (el.tagName === 'INPUT' || el.tagName === 'TEXTAREA' || el.tagName === 'SELECT');
      if (!typing && !document.hidden) window.location.reload();
    }, refresh * 1000);
  }
})();
