<template>
  <svg viewBox="0 0 360 165" aria-hidden="true" class="peak">
    <defs>
      <linearGradient id="ice" x2=".3" y2="1">
        <stop stop-color="#cee9ff" />
        <stop offset="1" stop-color="#f7fbff" />
      </linearGradient>
      <linearGradient id="rock" x2=".7" y2="1">
        <stop stop-color="#1685ef" />
        <stop offset="1" stop-color="#003ba1" />
      </linearGradient>
      <linearGradient id="face" x2=".2" y2="1">
        <stop stop-color="#fbfdff" />
        <stop offset="1" stop-color="#80baff" />
      </linearGradient>
    </defs>
    <circle cx="266" cy="72" r="35" fill="#ffda35" />
    <path fill="url(#ice)" d="M0 102 40 69 65 99 110 48 155 103 216 67 264 102 315 60 360 94V165H0Z" />
    <path fill="#a8d2ff" d="M0 126 48 85 70 101 120 66 195 135 257 108 318 76 360 110V165H0Z" />
    <path fill="url(#rock)" d="M32 165 103 93 126 102 195 36 231 81 244 77 310 165Z" />
    <path fill="url(#face)" d="M4 165 103 93 94 127 125 101 195 36 155 114 169 113 125 165Z" />
    <path fill="#fff" d="M144 85 195 36 231 81 213 72 218 92 190 67 164 96 170 73Z" />
    <path fill="#428bec" d="M150 165 193 94 205 130 244 77 226 136 261 121 267 165Z" />
    <path fill="#0656bf" d="M360 99 311 128 278 112 251 144 198 165H360Z" />
    <path fill="#83beff" d="M0 111 51 133 88 119 125 154 161 165H0Z" />
    <path fill="#e9f5ff" d="M0 137Q66 115 165 151T360 129V165H0Z" />
    <path stroke="#354057" stroke-width="3" d="M195 41V5" />
    <path fill="#eb3647" d="M196 7Q208 1 220 6T243 5L235 16 243 24Q230 29 219 24T196 25Z" />
    <path d="M20 50h39m-22-8h25m213-17h27" stroke="white" stroke-width="5" stroke-linecap="round" />
  </svg>
</template>
