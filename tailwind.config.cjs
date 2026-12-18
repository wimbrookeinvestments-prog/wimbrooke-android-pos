module.exports = {
  content: ['./app/src/main/assets/wimbrooke.html'],
  safelist: [
    { pattern: /^(bg|text|border|ring|from|to|via)-(slate|gray|zinc|neutral|stone|red|orange|amber|yellow|lime|green|emerald|teal|cyan|sky|blue|indigo|violet|purple|fuchsia|pink|rose)-(50|100|200|300|400|500|600|700|800|900|950)$/ },
    { pattern: /^(flex|grid|hidden|block|inline-flex|inline-block|inline|items-center|items-start|items-end|justify-center|justify-between|justify-end|justify-start|w-full|h-full|min-w-0|max-w-full|rounded|rounded-lg|rounded-xl|rounded-2xl|shadow|shadow-lg|font-bold|font-semibold|font-medium|text-xs|text-sm|text-base|text-lg|text-xl|text-2xl|text-3xl)$/ }
  ],
  theme: { extend: {} },
  plugins: []
};
