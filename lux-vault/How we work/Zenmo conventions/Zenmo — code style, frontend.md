# Component size

A component has a maximum size of 200 lines of code. This includes the HTML, CSS and JavaScript.

When using Tailwind this maximum is 150 lines.

Exempted are components which are mostly content and contain no logic. These have no maximum size.

# Component scope

These types of elements should be standalone components:

- Customized buttons
- SVG's
- Form elements except for the simplest ones
- Panels

If only so we can give them recognizable names.

# Avoid Tailwind

Reasoning: Tailwind is a powerful tool that enables CSS experts to read and write styling faster. For programmers who occasionally do some frontend code and only know the basics it adds a layer of abstraction which they need to learn but doesn't eliminate the need to understand the underlying CSS.