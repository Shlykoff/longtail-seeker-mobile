(function () {
  // Demo video: swap the poster for an in-page YouTube player on click (nothing from YouTube loads before that)
  var open = document.querySelector('.demo-open');
  if (open) {
    open.addEventListener('click', function (e) {
      e.preventDefault();
      var box = open.parentElement;
      var f = document.createElement('iframe');
      f.src = 'https://www.youtube-nocookie.com/embed/' + open.dataset.yt + '?autoplay=1&rel=0&modestbranding=1&playsinline=1';
      f.title = 'Tail demo video';
      f.allow = 'autoplay; encrypted-media; picture-in-picture; fullscreen';
      f.allowFullscreen = true;
      box.replaceChildren(f);
    });
  }

  var reduce = window.matchMedia('(prefers-reduced-motion: reduce)').matches;

  // Back-to-top button
  var up = document.createElement('button');
  up.className = 'to-top';
  up.type = 'button';
  up.setAttribute('aria-label', 'Back to top');
  up.innerHTML = '<svg viewBox="0 0 24 24" width="22" height="22" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M12 19V5M5 12l7-7 7 7"/></svg>';
  document.body.appendChild(up);
  up.addEventListener('click', function () {
    window.scrollTo({ top: 0, behavior: reduce ? 'auto' : 'smooth' });
  });
  var ticking = false;
  function onScroll() {
    if (ticking) return;
    ticking = true;
    requestAnimationFrame(function () {
      up.classList.toggle('show', window.scrollY > 500);
      ticking = false;
    });
  }
  window.addEventListener('scroll', onScroll, { passive: true });
  onScroll();

  // Reveal on scroll
  if (reduce || !('IntersectionObserver' in window)) return;
  var groups = {};
  var targets = document.querySelectorAll('section h2, section .sub, .steps li, .card, .gallery, footer .row');
  var io = new IntersectionObserver(function (entries) {
    entries.forEach(function (e) {
      if (e.isIntersecting) {
        var t = e.target;
        t.classList.add('in');
        io.unobserve(t);
        setTimeout(function () { t.style.transitionDelay = ''; }, 1300);
      }
    });
  }, { threshold: 0.12 });
  targets.forEach(function (el) {
    var p = el.parentElement;
    var i = (p.__n = (p.__n || 0) + 1) - 1;
    el.style.transitionDelay = Math.min(i * 90, 360) + 'ms';
    el.classList.add('reveal');
    io.observe(el);
  });
})();
