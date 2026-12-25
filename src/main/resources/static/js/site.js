/*
 * Small helper for the header. No libraries, no tracking, no network calls.
 *  - marks the page's own item in the navigation with aria-current
 *  - opens and closes the menu on phones (without this script the menu simply stays open)
 */
(function () {
    'use strict';

    document.documentElement.classList.add('js');

    document.addEventListener('DOMContentLoaded', function () {
        var body = document.body;

        // The active item: body class "nav-rooms" marks the link with data-nav="rooms".
        var active = null;
        var classes = body.className.split(/\s+/);
        for (var i = 0; i < classes.length; i++) {
            if (classes[i].indexOf('nav-') === 0 && classes[i] !== 'nav-open') {
                active = classes[i].slice(4);
            }
        }
        if (active) {
            var link = document.querySelector('.site-nav a[data-nav="' + active + '"]');
            if (link) {
                link.setAttribute('aria-current', 'page');
            }
        }

        var toggle = document.querySelector('.nav-toggle');
        var menu = document.getElementById('site-menu');
        if (!toggle || !menu) {
            return;
        }

        function setOpen(open) {
            toggle.setAttribute('aria-expanded', open ? 'true' : 'false');
            menu.classList.toggle('is-open', open);
        }

        toggle.addEventListener('click', function () {
            setOpen(toggle.getAttribute('aria-expanded') !== 'true');
        });

        // Escape closes the menu and puts focus back on the button.
        document.addEventListener('keydown', function (event) {
            if (event.key === 'Escape' && toggle.getAttribute('aria-expanded') === 'true') {
                setOpen(false);
                toggle.focus();
            }
        });

        // Choosing an in-page link (Facilities, Wedding, Around Us) closes the menu.
        menu.addEventListener('click', function (event) {
            if (event.target.closest && event.target.closest('a')) {
                setOpen(false);
            }
        });
    });
})();
