package dev.jayver.client.fabric;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.AddressMode;
import com.mojang.blaze3d.textures.FilterMode;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

import java.io.ByteArrayInputStream;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;

/**
 * Crisp 64x64 anti-aliased thin-stroke vector icons (Lucide geometry, 1.75px
 * stroke on 24x24 grid, 4x supersampled) registered lazily once on the render thread.
 */
public final class JayverIcons {

    public static final int SRC_SIZE = 64;

    private static final String B64_PERSON = "iVBORw0KGgoAAAANSUhEUgAAAEAAAABACAYAAACqaXHeAAAFoUlEQVR42u1bT2gUZxT/vdlNi01jRRNsCmkFIdT4B1rBpoES"
            + "7cGjYE9SaL3Um4dIj4L14MlLvPRQUJC29JhDQPFUD0XagjREYlOrB0tEU6LVSFk1uzu/Hvo+eDxmdXczs5lt58EwszPf9/59"
            + "b96/bxYooIACCijg/wvSSWIkRWlG4ZbjIwZAEeF/SsskhWS5hfFlVVb3WwDJkojUjQW8C2AUwDCAAR22BOB3AD8B+CVYgJ3b"
            + "rStf0nMfyc9JzvLFMKtj+yyObhb+AMkbTsiqHit6hN8WbpA80JVKMMKfcELXSdYShA3PazrGPj/RVUowwp9SAYJQsZ4tPNLD"
            + "gh1b03unukIJRvjDyvhKguCXSX5GcifJfj126r3LCYpY0d+Hc60EkpGGuzdJLies+hLJQ03gOaRjvTUsK24hGeV59c+ZdzrW"
            + "4y7JkTBO43xQmOh12eAY0TlhfvAJ53JpBWFFSA6RrBjGg0Mb1+c9TeDq0fO4cZwBX4XkkKWZFwWU9XzUOL6wamebFT5BCWdd"
            + "hCDJo5Zm3sx/yphsrEzvUhMvtYJP5+xSHBbnVK5eg5CzK9PXzYqR5PxqGFWc8w7ndaPwVafyab5HrwDod1XeLRGpt6MEUwfc"
            + "cjj7lVYqkKYCygD8e15ZzSrp3Iq73aO0cqeAZwnMbtLKrp36PvQFNnmlKq18KEBESFJEpALgniuzR0j2ikjciiUovphkL4AR"
            + "h/OeiFR0DPNiAeEdnzWrHQMYBLDXjWkF317FERs/MNsGvo6FwYMmDwhx+0orXR7bPSJ5JQHfwdxlgyal7SW5YLLAUAccDwnO"
            + "8zI4jf0hCTpu6oGQDS4oDelUy6ydbHDCxe2wchMuvpfdUTLPJ9zcqsWRqyzQWUFE8iWSM06AYAnfktz2HBzbdIydE3DMKO4o"
            + "zdWXlJUQqfceAfAzgFcB1NVhxep0nwH4HsAPAP7QqW8B+ADAhwBeNmPD3L8BvCcivwYa3dAU2a/VG11t8CKouRK4QnJ/t7bF"
            + "xkjeTOj7Vc21/237gTdJjnV7Y3QjyS9JPnErHTsPb+GJztnYlcJ7Jej1dpKnSc6RfJpg+k/12WmS25NwZAGSsQIiAJGI1Nz9"
            + "LQB2ANist/4EMCcitxNCa5yl05MMBUdgnOR6AO+rp98B4HUA69Xjh0LqMYBFAHMaIX4UkcdJ+PJs8uLMfozkVyTvsHW4o3PH"
            + "XAIleRU+MtejJC8kbHhUE7bF/PZYNWED5QLJ0SRaefP460hOGgFiF96azQPsnNgocJLkujSdo6QgfFlEaiTfBvAdgHe0bA3Z"
            + "XOxK1wqA2wDuAljWe68BeAPAFtfuqhsckfI7A+BjEfkt0M7Dyu8zuzm+CCLJ+yTPk/xI9w6iBpXgkI45r3PYoChaIrlvTXME"
            + "I/y4SXlr7vyQ5BckBxsIXAot8ITngzr3YQPcFbPhUloTh0dymOSDBtXbNMmtzoOXGlVzpposuUiyVXElVZcPSA531DGGUKcO"
            + "71qD1TlpfUQ7oct/V0TyZANa15SXzoRIY/qTZgvcvp/HzIpHaViboXnM0Qq0JzvyKhhGdptKLvYrr60vSdnqehIsITZ87M5c"
            + "Cebdv5TQrLy4GpNvsVl6MYH+pUx9gVn9Pa5ZWdfPXIay/njBfFMwpDTrrvm6p1UraIfZI6bvT8VxRkQWAJQyrdz+xV1SWmeU"
            + "Ns2+wZHMPL+e+0guOi/8F8mBTn26YqxgQGlbXhbN94WSpgWEcWNaw8dG89MisqR1f+blqtKIlOa042Wz8ti0bM0qIGhzg56r"
            + "Jk+fMh9BdwrCxsiU6R5XHY+StgcW7e/Nmxz96lrs1LidqKuGn3nlsWl+Wt2xJcl+AJ+o1r8WkUdp7dS2qgTlZwOAT7Xi/EZE"
            + "7mfGT6Mcfi07UKvlR9okGuJsfa3/3JA3fgoooIACCiiggO6BfwBP4nKpsZ+LQQAAAABJRU5ErkJggg==";
    private static final String B64_PERSONS = "iVBORw0KGgoAAAANSUhEUgAAAEAAAABACAYAAACqaXHeAAAHEUlEQVR42u1a34vUVRT/nO/srqL5YxcrW7cVY+0h8Ae1YNCD"
            + "khUIWlCgD4GgpeSLDyn5FwQVlJj0tJkgvYRZ+BBBIrFoYmauSihpaBb+Aqn1x1buzHw/vZwLh9Odme/Mzoy7NgcuM9/vvffc"
            + "e889v88XaEELWtCCFrTgfwvSCKQkkwhuikh63xKApADIASiKCGsdMyEJQDInIkXz/CiAxwDM0lc3AFwQkd9LzZmQQFJI5vR/"
            + "J8nNJL8jeYf/hTvat5lkZyCCcsWEPbzo/7UkL7kDF0kWtBVd3yWSaz2eiXb4RH93moPlzaHL/Q+w0+Iqx2Uk21y7d9xj2H63"
            + "OXiRZKqtFIT+oiHEbosztk6WvTRNCQblRfJNAO8DyANoB5ACSHTYUQDfADinz48DeAHA0/ocxoa5W0TkA4M7CSZTTepTAPoB"
            + "zNH5lwEcB/CjHddwM2vYfj7Jf5SlUyPjF0muKjN/lY6h4ZiC4pqvuNsM628keaoMR53SMWKI1RTW3+VYnyTPkew1hPIym2hf"
            + "r46lE4Vd1oySPOhEJ09yVFveidpBkj0NJYKh8oMkh83NF/UGF2l/RxkcHfq7SOcUDSfcJDmN5EMkz+vBRp01CWCty6i5gO6g"
            + "VBtBgMCaL5tNhNsb0L72DHja9XcgwkUvkdxvDs+ICfWm1o4dVOuQ1N1CGAK8bVgybGCZdYoqiZGOXeZ0Qer0g/39geR6kk9q"
            + "W6/vYkR43e63EfK/xy04QrLbiklGUerWuXTynLqDfRLjLJLt2kcnSme1TxpFgM8cAf4g2VUDAbp0rj10asSLJE8Y5dmurJ0Y"
            + "MUp0DI1FIsklWX2EpAaf4ZZ7/wCAzir8ijCmU+fG+kKkuENEUpJtIpIXkVRbXt+lAHaYOSG46s+6n1q05S+6mOiC7QD69Waz"
            + "4AsKql/nFt1GCSDI70kdG3NwUu07qc9thnDdWQ9TDQEC8iO6YTt3UzXxvY7dVAJ/U6EaAgSKHwNwQYkQuGApyQ0iUgiyWsKL"
            + "bNcxGwAs1bk5w1GBbQv6f7ESK7bPRPsW63PB4LjSKGcomMKtxoYHh+guyTURk5dz79bo2KJzoz83VqFpSrCmHADJqcadLTgz"
            + "NkByQWTuAuP80MQBwYubSfInY9LGlxmMmMNnHAd4Gz5E8kttQyXGBIdqqeJ8o4QXeO8doRJEWG02kHe3GoOCOXTY/OqwYRWZ"
            + "wXHpCpfRBytJXnVZoXwkesu7bNBVkivN4UOo3W3Ea/wEQxU4oUfle4SVYUTH9nhFZRRez7gLh7OkpEj2qYX4Sm/khrZz+m4r"
            + "yb5y6SxDhKYkROpVFxC1y0UX9k7VxxERybuDp2UKKE1LiTWiMhQcm4I7RJtxnDJVhrIUT8ZaYJE6HDzR2y/UoETTSrdmYgyJ"
            + "uM7pWEtsUme2nw9gIYAnlF2nmwjyMoAzAE6LyPms4uDDaBdP3LPCiFV8vSS3kTymLm4luKtjt4UkakwhuoKIlPBKm1sgcbXA"
            + "2SS3a4LUOzvWZFnT5Z2kYcUx28QOSQnrMJnkDG2TS6TaGmcFApVFhFrXew/Aw5FILERvfjOpNonE/dcBvCUie8x6swA8B2CZ"
            + "itUjAKZp920AVwGcBvAtgIMicqMakao1JZ4j+ZHz+kq5v3f1hodLiIZ3i0nyQ5ILtWZ4jdnhms7t8/7EmDlADy96W3sBvKg3"
            + "novgGQTwNYDvAfxm0mfTAfQCWAJgheYCfBIkcI7NDRTNGJbYu5i93AbwDoB3fYmtHjK/zwUe9tY/JdlfBd5+nUOHqxjJM1QK"
            + "hgquwkSSB0ymOhmzttdaQOzwF0muKKGZE5M/SGIaneQKUwsoRFLkAa6QPETyC22H9J0nRmr2+DPJuTUTwRz+WXMrdqNHSM6p"
            + "RQNbTU9yjuKKccIBkstJzojgmE7yea1T+IsJez2jVqO68Njc2iRFQvelx1DY1FgSDyaknqE46dj+iCdajNiaJDnsDh+Isq/q"
            + "9JjZ2EZ3+KIWM+bVK+dmOGGe4i4a2SbJTTFCW0fJ5BR2OyKE31er2q8i79D8WuoSEuvqnXIyh1jnEh4hx9dRjoWtN2gqVwWj"
            + "F37VPGbl75HMjSx3mpYkj2ctgtbCCYr7eETklle6QaN0p2j+IXV7fy12cUkZ3+CVEHGZvu3qYTXC9xbFvd15j9S9lPVb1N7n"
            + "ROQvAFsi1ab1xreoGN6C5FHz+UqB5J8kZ2Ytgo7B25ypa9m1j2Y1Z4YThpyX+nfwFC2echxwWD2sSfq7X0SGNQHBBlw/Ffcw"
            + "gP1u7cNVxC6hYrRXx4+q5zoZQFdFPMZ5maI++QmSH2s5u6EfNZq1u3TNE7qHKVnXNhwwl+R14ygNqllPGpISG09AUpSj+gCs"
            + "BXATwICI3Ap91cYBTf0qsx5rZ51zX3KAz1cG7T9ePtFvQQta0IIWtKAF4wP+BTSn/IzWd4nWAAAAAElFTkSuQmCC";
    private static final String B64_GEAR = "iVBORw0KGgoAAAANSUhEUgAAAEAAAABACAYAAACqaXHeAAAF8klEQVR42u1bQWtUVxT+zsykaY2aulAQISGCRYrRiBTE6iYq"
            + "tgpWqEI3XSmI+APiqvuARVdCLf6BLsRSMcWW7rq3IYpmUaGoSAtKU2KMee993Zxrv17uZGbazExw3oXLm9x33znfOffcc849"
            + "7wUoW2836xZjklUADDjMLO8ZrZO0ZsbeVOErfj1I8pb3g3qvF4QfJbnEf9oSydFuKKHTGg/8DgOoAVj0XvOxjmOqddH5EkA1"
            + "GEe3HHI395ythmhU+w/72ERxhZmxFaF9j6cUX/F71kE8rSvAGeTq2MysaOD4KgAKAJmZkeSLxNQXZla4U3z9TCPafj9vuwWQ"
            + "NAdvAD4G8A6A781sPqWEsJqe4BQ+NkhyBMCuhOnvIjkG4KGZ/SnPVAEwRd8VNgDgIwALAKYCxlYtoaHwJCsk3yJ5Q8LXLySH"
            + "fE5N5lbl2S0kz5L8luRjNm6Pfe5Zkls0cwzJkvAacgyh3XCMlRVNrIJAJI9J3H7lv2dFCX3yzCjJr0k+TwhZNDn23GmMCt0+"
            + "EX7W572SvOKYYl4pBQSNnxSGFKYPSA77nA0kL5FciBKduGcudOG/U3NCW3CaG5zHsPNUDAHTScW8klvASK4jeTdiHK73SH4m"
            + "q0IXLI+EabYt+bOZjM06j3t1MNx1jNbsFrAWlBCczhCAHwC8ByBzR1pEoS0Xz6+mOAPgZwB3ADwE8JePrwMwAmAMwIcAdjRB"
            + "K/AMGGYBHDaz3xpFppXwBbr/ctnDufdCVm6e5Fck9zaT57sD2+vPzIslxfSVt/qhKtrZxB8Mk5yWfZxyZt+Q3B4rkWTNr9pr"
            + "MXiS251GinbgOy3+pzOpvXjiE9FqhxVZJHlGlaahKYTKqFsUcmvy/BmnqTyCVZyII1DbixkO8F3xxLkAm5PzfU3N3gWtNDD/"
            + "avR3TeoHcwl+DxxLpSNFFfEDl6OVyEi+JDmeyAn+BY7kJpL7SX7qfT/JTbGSExY37jyyyPIud2r/VxzcdjfJGMjphPC6osdJ"
            + "fkfyWSLsPfN7x+s8G5RwOqH4RcdkbS2oyOpfk/gbhL9eT3iSI1760hZifCbmHNotPzPUU8J1UULIAa611QqknLXZ92IhIekF"
            + "ya26AnLdTfKRAM4EeOp3UOgjkrsjWsECtzpPxTBHcnPbymrijM4ltH81WvEAdIjkkyhVzZbJ/rJo7hOnoYoNPK4mrPBc28Kh"
            + "ALjpGl+SFdijp0CZeztKVYOp/0ryIsnPvV/0MZ0Tnrkd0aw6rz2y+gHLzRWxgBB+pPf5dZDk0wjgTBTHUydHXd0vSa5N8Fzr"
            + "93Ru8oQnecRMNO+pY1TMtTgcN7XSde5tkwwsML0SbZGwUlPipYNAl6Lk6HUWKOOXIn9RkJyKaAdeV0QBAde2VmSrJao+Bckd"
            + "AMYB9EnxNAfwvh+g9KBxJ3Fg2ghgnxy2qn74uSAVnixVQQJwAcAnfjjKfWwfyY1m9kckxB0l4TgnSN5zngHnEoCfzGymbrVI"
            + "zOtQdJav18JePSJ7M9A4IPl6sJTJRg5KVnYyWlmSPJDgcyTCslxbIHkoDpUpc58A8La/sMiinieO0nMJGpvkyBrmTTeTqvqc"
            + "aeFRRDS1zSWO9XkC96LLNLGa3gusipZSwCSAlwD63Udor0Z7DgDWJ2j8LvTDvJ3NVGp9zs5oXytNbesjLMHfxLj7XabJuk7Q"
            + "zHJ3ED+S/GAZJ3jazTJUZIYT5nrfzXO9mOcpkl8AyJYpo5NkP4BTQtOc1v2EUoZlqwWc1wA0coJ5GQbLRKhMhcvDUHkcLgsi"
            + "ZUmsLIqWZfHyxUj5aqy3X46Wr8d7/QOJ8hOZ8iOp1mJ/b34mJ8XKIOBRz+AG6h0+4qTGxwZJjslJTg8/V/3eYCJsVpY5nA04"
            + "lqOKsWNFxUahTYormgidj3wDSZ6PE6FmaP9f/CvxsXTRoMgZ6ofwKk0OYE1i6hoXqGpmS9HLl7q0u/6xdKv6c9Ap4Qq/V+kg"
            + "nq6+F2Cd311/L9Ap4c1XLrz/I970thr/aaqbSui9f5uLc4pGY51o5b/Olq3H29+RUheaemPF2AAAAABJRU5ErkJggg==";
    private static final String B64_GLOBE = "iVBORw0KGgoAAAANSUhEUgAAAEAAAABACAYAAACqaXHeAAAGm0lEQVR42u1bz2sVVxT+zuQlSlCsBdNEupAISlMRLI2NuJGC"
            + "CIKCUNwUxI30Tyi6zKLQnSCC1Z3gsioWUdtqRRcqSqVCEYWoXWitpOii2JjkzdeF34XDcWbeyzOJ1vcuDG/emzPnfOfHPefc"
            + "O/OAzuiMzmjnYW9CKMlCuWbGd84AUtYAZPopN7O8hDbzdAA410axOVQ8A5CZ2XTJtV4ANf00DeB5kWFI1qqM9tYZQMohAVYE"
            + "fAzgMwCfAPgIQD+A9wAs1G0TAJ4BeAzgNoBfAVwD8HuKgMj3rRskswRS34dIjpL8jWSdMx913TtKcqhMztuifJc730jye5Iv"
            + "gkLTJKf0WdcxpSN99zR+vBDPjUUy36TiloCQXEHyaACelMsLvMsGv+XOSH4cJbkiGaGsosxLyLvz3STHHfDpEsW9onWSP+qo"
            + "Vxgmd9GR+I2T3F2EZV6VJ9lN8lDweF4QwlH5MZIjjt+IfmNFvkgG8BFxiGT3vBrBKb+Y5NmguPf6Q5L3ghdzko9JDqYSpzIH"
            + "koO6FvncE6/IJxniLMnF82IEZWAjuYjkZQGYdB5KYz/JtSQfCWzuPLtNvHoc3x59bnNRkO57JF77QzR42ZeFyebMCCnhKezP"
            + "BQBTzltbRL/PXUuAj7vmpqjhAcnjoWqQ5D5d2+KiaipgOCdsc5MYHcDDJcr/TLJfNL0k7zvPp2y+1leOWEp1bW0ojbl49Yqu"
            + "X7KKjHC4zMCzUudJ7ipR/gcXxl0kN7tQTjRnGs1Tl1/OhDJK8Uw4eiSzyAi7ZrVPcPP+Q5JPQ9NCkr845dPnQZeoEt1O8alV"
            + "RZlodoZpkJM8GGT0SDZDc/VUWGcnHzirHwvCcpJ/kFwW6Gokb4dkNU5yadVS2F8judT1FYnHbTcNk6xlwpAHpxyblShwgta7"
            + "+u4bnU0u7DO3Bog1+0SzgJzMEwW9xZCLykS3KTRK6XN9MzIbhUhai+91K8ccQBeAI2Z2kWTNzOqO17Cu1x2fC25foOEKVbQX"
            + "3G918RxOuM2sLtkXARzR9dytcvcGHVpueFYrwfgm5G+SfX5l5sLzQPAcSQ4326g4fsOu+UmRdCDIynT0CZPHOElydSO5WRPR"
            + "8SWAbnkhl3UPm9kTeSJ3kQEAa8J+wziAuzPwRqK5q3t91KzxsiQ7E5bDos2FtVvYm4n0ysbnVujFJ9S2mvOWucx8P5Snq42S"
            + "X0UyvBp43XdVwEKVGhQ2vxa51agxysrCUDsxqwEMOa8YgEtmdu+lA17ZnenT4cdYC17Iwr2l/IXBhOmSixgK+2ozY9k0yBoA"
            + "2OASWjLCKVk0K6D/QHt9dPQPWth+s3Bv4tcrGRF7JkynHH1KnBuqdG3klU/deSon13SeqeZ3AejSZ5+bo0mJx7pWUzg2PBKt"
            + "9gjh5jYA9HmZSoiZMF0LWKMOr4yyriwJWxW88sjMrhfQ1zV1FhZ4cUxlsj6DCEj8xgqiZ2EFv+skHwFY7n5bFXSqNgBJM7Nc"
            + "Vh4IlydIfiELM0THJIDNBYA3aiFTKwNREpnTANYV8Nui+dwTjGD6PhF4DZDsUt9g8TmDlRiAJBepFA1I2Tez9/Yajaww/wlg"
            + "lZn9U2SAWoPpsaAsPCuSV1YwnVp9utMKv9j6LqjSM0Obj6oImAbwogkLN1vTZ2vMlN8L6TJjA/yrx1UDCvsagHsAvm6QBL9y"
            + "yS4D8A2Am6+RBPcFft8B+KkiCX4LYNBhfiZdWloInQ+t6MMG9+1wbXNqR7e+xnJ8awG/HQ3ueRgwn69aENUqPJCrCnzusupy"
            + "rexuOhq6bnGiYFGzUiW1G8BUk7on2pUho6dS3OVkmsOyTj2Aj867QaempwAA3AjZv4aXT3lvqA+flnWhOvskhDAA9LsaXG/S"
            + "86Z7+p0BUu55omtI/NQN1oUtVqobrSSUZKkrrqdOHtiuWpoX0P8F4LloE/2KFjYmGO5N/J5LRuzscmHa7uhThFyp6gQ7y+Gq"
            + "hkIhdjKssBYA2COLp5cWqCX0pFvBweWAJaKxJsOfJJe4HJDGAzObdMv1tD1GAHuEza9cT0qHrlYycHtviWlBlJnZHQCnNa/S"
            + "3H8fwGjakmqQOAFgpGAPoRSTaEeaSGhpS25UmHJXMU6b2R3pkLdah9/5bfHOg5HOo7HOw9GmjdC+j8dDY9SeL0iEfNB+r8gU"
            + "zNP2e0mqwAjt95pcNILO2+tFyZgYdd5er8oW9Qk6b5+XpQsqxP/udfm2/8NE5y8z85Eo0Y5/mmpmz69gE4bojM7ojM6Yx/Ef"
            + "GgO9ifGlC84AAAAASUVORK5CYII=";
    private static final String B64_POWER = "iVBORw0KGgoAAAANSUhEUgAAAEAAAABACAYAAACqaXHeAAAF00lEQVR42u1aTYtURxQ9t7sdlWAwYQgRQkZFJGYWgsZNFATH"
            + "jS7cDLibnU5E0GBIQMR/YBCDGxdZuHE1OxFXo0GE4CIIMpDEjcHEmDiEKNEwOtPvnSzmlLlUXtv9pt+HZPpCUU299+qeuh/1"
            + "caqBgQxkIAOpSUgaSVuug29m/V42nle9muRq37YcBt9QfYzkzyrH/LPlMPit/K9srcMIVVs8hPmHAAhgQYVq8+9UIq2agqGt"
            + "gTbcoNt1AKkr56zHtv+tAV4bGRhguRugsElQy5dpRjczS0rYOTLoMLP0tTEAyUYMiKSZGYvaOcYGzdJZSwqQbJlZSnKU5BTJ"
            + "GyQnzIxFbG+DIUlOqO8pkqPS2ao1fwIAkvtIPo52dns6HXpIHtQ7bRWSPPiK9/dEfT8muc9jqDwC5Pk2yQMALgNYq83McwAJ"
            + "gL0FrO/h273q87l0rAVwmeQBYWhVagCSTSneDWAKQBNAqnqF6pvh9X6CTPXNqO+ga4rkbmFpVhX2DREZ75F8pJBMSKaqSfJU"
            + "1sEmbwpEB6hTHXQ9Ehar5CDlBjHtBpGqTkhOdCI5lmKA6LsJ6fA6SXK6EmLFATksxQtRfUjPV3T5PpcBfJ8kD3XQfbhUIwT+"
            + "juRbCrvEeYMkz75q8P0aIDLCWfd9wPFI2HLxjHlypqmNzREA72giovqYAXBS4Ms81obJ7qR0NoQhFaYjwtgs1ACyaCL+btIN"
            + "3FROmNk8FvfALGv0oW/pOuH0B0NMCmPSaxT0GgENKR8DsF7KghGum9k1LY1J2ZOwmSXSdQ3AdTd4CtuYsDaKNECw5rgLudB2"
            + "XtauktAIeX7e4QspOZ5nA9boJfy10RgCsMt13ADwG4BpWTyP99ljWydJpHNaGDy1tovkkDBbEREQOlmv4uWmmT1TSOYZQMtF"
            + "UvBcK89cIJ3P3I4TGTgLNcBmgfSevpUz/IORvtc3K1RMbXkiIaTBLR8Zwri5DAO87wCGtrvyPHv0XKpz/B0AxwH8onLczO7k"
            + "PONTuu86nIywWi+h2KsMOwOEdXY2b/7KCGZm50l+rbY5taVLmEdmnTPbEdZCGaGVGVHxYqnruXJ4zp0ul7qEvsjw9soyDJAU"
            + "SalpPbfwu2BaLynDAE+iNbchYmLJpEefu8agM2Dwe5MnZZwFHkQGAIANBbA+/RpgQ4YBHhRpgDDYexnfbEP9si1jPPci7P0d"
            + "g1WvITkbncFnAkNUAyFr0j0TYZolucZjL4QGU31VTMyCo6W2C0yzwsE3pXO7o8gCpqtZdFzfp0HVV9wRNFH7ZJlH4C4T6KQw"
            + "JA7XlX4I324RsI7kU+f9lOQzkiNVkZKOlB2Rbo/lKcl1eSJgKXzgRZdzgc66pGetCgwQLmMuOVos5P/F0nhBZ/lRKUwiZna8"
            + "GydYAIbACY5HjHQiTKOlRqKLggsuCgKAJyS3lBUJzvNbpMtPfiR5oTTvR1HQIDlM8lc3+HBJ8RPJjUVHgvP8Rumg05sKy3DA"
            + "V/oSpHp/tP6GVLhPcoczWLMfXW4C3qG+va6ge3/p3u8QjqcFYN55hSTnSB6NNi2tbpsmt7lp+fdIHlWfXkfQebqqCbiTEc5l"
            + "zAdBviE51sGzrahkXYmNqQ9G94LB8+dqGbzzVkiHMwKUZtzbUX9s+ITkph4iYJPeveG+b0d9k+QZvyvs90TVzznBxPJ8CuBL"
            + "HbHb+Pcau+H0zAP4UeU+gL/U/iaAEQAfqAw51id1u73Q9+dm9pXmB9axE+0UCTtJ3naeW3D3f232Lv6bBdd+m+TOIjxf5pyw"
            + "iuQXJB9Gg1qIynxU4udeHqrPVbXlfJ4zg34Pk/wsiohYUpfTWXJbfQxn6SiSVSk0JbB4l5i4to+w+D+fjwFsAfAugDecfgL4"
            + "G8DvAH4A8C0Wb5y+i/YfadH5bmXODVi8Um9H7UMA3hZ1vVrNcwD+APBnuGWOUispa6KzKiZJuCvsbgywPP3ysrPsGb4WKsvp"
            + "9inAApjigQxkIAMZSB75B2hsHc+58V2aAAAAAElFTkSuQmCC";
    private static final String B64_GRID = "iVBORw0KGgoAAAANSUhEUgAAAEAAAABACAYAAACqaXHeAAAE7klEQVR42u2bz2tdRRTHv+e9vKZNEBIUCa5KLVIUJJGii0Jc"
            + "uHNZKSUIwVVd9R+wXWblf+DOjQhp6667bFqQYAhSpEhRLF10oaIx0JrYvPfux0XO4Hh5eW/mviSL3HtguI97Z+Z858yZOT9m"
            + "ntRQQw3VmSy3AZDdxsyoAu44eaWAaQOtMdq2j6p+qW0rp62lzkKQLDAl6VRC+zATO2a2F8CZWTFqAKEOcErSVAavPTPbGYS7"
            + "kgAAiwb+kaRPJL0t6aWMSflT0oakL8zs/jAhhG/AoqRPJb0r6eUMXs8k/SDpSzO7Ux5D9vpzdToNrHI4tBJUfJDa+3PlkHit"
            + "OvZWlb1EYb0Dt73DPaDnZS+j9ICuPwFulIUQDf6G14nb5PIKbQBux2PJ2rT8eTkaPEAxxowUEcAL0YYVBH0h+j4unxjz5YO0"
            + "TpImRmwq1/x3y58m6RdJ30d1hlFH0mK0jnGey5I+834lqfB3bUm90v5xX1I3cUN/R9LrJczXJH2TiPe/3RM4AzyNVBLgZ2Am"
            + "U5vmgec+M11/rg3QgLVSnefAfCavGccYY34KnDnIr5gY0t/pyAQVPjubZrbt5qmfMCOY2QPgiaS3Ii2aLmma/J1FdZ5423b0"
            + "fhi1HdumpPMR5ikfy27OEjiIwo7aN7N+igmt6tCEdWtm/RRTBoQZztrwsj27CjZ1HNeUI8amlmpOjQAaATQCaARQa8r1A0Jg"
            + "YQkRlgGKXNIqJrDFfiehr1H8WkctgBCvp9jc8L0HdCoIoGNmvVR/ACgc26E5QjuStqN6SFoEFlza7eDLH1DawARwRdK5yMVF"
            + "0lbUb8CwVapzDrjifYzk5ZgWPPgi6nfbx5KmAcF9NbMXwIaksxGwVyWte0Q4bGbCIDqS3hjw7d6AjNQ9SR9G7zuSViX95NGg"
            + "jeAnjwQnI2xI2vCxtEe574PyAZc8ogoR2jhxeojz/wLmPOMUlzn/VkSRXNV8QIgqAS4NywekZIRWoo67XnKyNN0IDMDVIRmh"
            + "q1G9cXgVpRRcvrXzWQnAbgK7Y+bofgeWEnKCS153HNoFbkYpdhsnLR52/jclLUl6LyMrjKQ/fH1/ZWa/JmaF5yR9LOl9Sa8o"
            + "/QDnmaTvJH1tZj+mpOGz9oTj6Oc4eSlDsmEdtTzTQqapDUkUUpefZ3NwfskpgYAxdeZr7wo3S6DZBGtuBhtHqO6u8Khw+Hpk"
            + "8oIavagYDIVjrxlJy2b2OTDhAVgPWPZvvRKuqsFQwHdd0rdZa9+fk8Dj0uz9BiyEGxyp4bCrZ3zsdTdan0Hb7pbq7OWEw14W"
            + "HGOsRY+ByXhsqQKYBbZKJ623qqwp4FGpn/Voow381kt1HlXcs26V+tkCZg8SQG5GKGRcQqpqlInFVb9bwRB1fYn0lXY22HJI"
            + "WWYvOyfodjrprM6TK4Uq3EbzNoX3oQR+hHRdkxVuBNAIoBFAI4BGAEckgAqRlY2Bz44YW74jFA5OEs/q8Ds+1Ua/3zac+qRc"
            + "kuq733EoAvhH+0dKs5GmXARmzGw7Y1bm9f/TJST9XZrh8C6ucxaYN7MHiaz6foXvYkm7d3wsaQLwGW6Z2S7wUNJrEcjzkjaB"
            + "3IuS06WocqMEsvB3H0RtpyWtAVUvSgbMD30s6dmhOl2VTYmu6ndZOgpVT/x1+dr/YaL2f5nJSpTW8k9Th+FtnYi/zTXUUEMn"
            + "kv4FL82cO+9uwFcAAAAASUVORK5CYII=";
    private static final String B64_LAYOUT = "iVBORw0KGgoAAAANSUhEUgAAAEAAAABACAYAAACqaXHeAAADAUlEQVR42u2bu2/UQBDGf2M7iURSXKBEinhISHSgNJQIUVEA"
            + "Lf8bZSS6CChQCoQoaSLokJB4NJQJaaC4hz8KZpE53cN2fJcNtyNZPuns3W++nZ3dmR1DkiRJVlmszUuSLEplzLTQDiTlkvJY"
            + "R7MNPqvZcAYoMCxpDdhsa0GL0B34aWaDioWamZWnJkBSFhqS9Bh4AtwGLkVGwBHwHnhmZs/Hsbc1qczvO5IOdH7kQNJOVYfG"
            + "FhDMHrgMvAWuA0N/R37F5tADtgL4DNwFvs+aDnUIeA3cAwbAGlACWaR+MGALWN8A9xsTICk3s5Gkh8ALH/nCCTHgK/DBO4pB"
            + "1oBbwNUKxoD5kZm9DDrVXk78vi+plDSQNPL59VTSVoRL4JZjk2MdOPb9qk5zLUCSmZkkrQMfgWvACMh95G+Y2VBSEZEfsAqm"
            + "T24JAfMX4KaZ9YNu1ReLGY1eAHqVuZUDh6EjMxtGZgGFYzt0AgLmnuvSn/ReVsOr/uNkfJOhCB2gHFtZQ49aBJzNfnvJsUCs"
            + "y9nSJBGw6gQULXMBFmFOoBWmpgSEkHgY4WAOw1KwSAI2JG371CkjnM4lsLEIAsJzDzzKinEvEDBtNtGtqQWs+7WyTrD0PXYT"
            + "ySfsxEYLtKC8yepWtJhn2RkQf+YWEAKLb8A7/60ac3IE3AGuVJIVfeDVtODklD5gvL/mGeywlkralnTs8XXf73st2tsba+PI"
            + "w9ZFRUTj/R37yjXxPKOxE/TEQl7DF4Rn1ieMVE/Sj45Xk2n9db4RGkliXnopPDNlYzLy/6yr6HJOfykWSAQkAhIBiYBEQCIg"
            + "EZAISAQkAhIBiYBEQCIgEZAIaE1ArHXCbbHNImBSLWDmKawYSQjptayGHn9lVk7wF3ACXKw0ulupxZlXJJV7es6m/Jfz50RX"
            + "HSkfMO2ODe6J69LIlDork1tWWryzMrnwcAeFkss8GGldKJlKZWsQcNpi6WUdjrYqlp43r1a3XL5Kwv/8wcTKfzLTeHlcyY+m"
            + "zst2OOYy3iRJksQpvwFsubPrrotk6gAAAABJRU5ErkJggg==";
    private static final String B64_SLIDERS = "iVBORw0KGgoAAAANSUhEUgAAAEAAAABACAYAAACqaXHeAAAFxElEQVR42u2bS4icRRDHfz0zm4dsfKAETCDmEBP04AMNiCui"
            + "keAj6kXZQMSD5mBQIxpyUchBBW960INJLsGDaCIiqCghiomakxB1DREUjSG7AcXTGhJ25/H3kGpSdL6Z+Xb2m93Z3Slo5tH9"
            + "1XRV1+Nf3T3Qpz71qU996tOCpVAkM0kBKGXwbYQQGvNak5LK7fpNQfPLAqJQIQRJGgTuBdYDy4GzwAngmxDCSRtfmjfW4FdU"
            + "0rOSTiqb/pO0W9I1UQnzQnhJJUkDkj5wwtYkVSVN2mvN9f0uae2cVIIJ7FvFvt9rwk1KqrvmFdKwfkn6Q9LVprxyBt9CWuEr"
            + "3aRvoxNeJmikc+59Ixm3dwYWrJRHEWEKDC93Ka4ENICPgXvsfew7AbwCjFggfA540sYEQMCkBcpRe05Fye3S7vi0soDT3mXA"
            + "buB+oOyeCcCV8Qft8xhwewjh74TX+8AWoG48AM6ZIihQAZFXHTgIbLPfIYSgqZpQ9PFdak9Ve33NnllsrjNgpnirxYVGhqt0"
            + "k3Z5WbKoksOcbgaqQA0YSFarkljRaQNEdcMFdfv+X+Ox2J4Pxk9dcP9gv1Wxube0sDyp6IAJvtSYDriWutBQCKEOlEzrAwZ6"
            + "bjLh6y4OpLyKahWb64DNvfMgKCnYSm4GHgYWJRbyEDDoNFwDHg8hfOZ4rAAOATfYuKj0r80ySl2whEng8xDC/ihDIWgvo2+v"
            + "iwENl/ffk/S8pDckjTm/jxhhrJVfdgOpTisNZhQ6MQ1eB/wCLGnjUjFNTpoVbQsh7JG0yNwi7xyntJLmjt2t/iRtSbJB3V6r"
            + "7nPNZYoP21WPEWmmYww5lnuuBJb0hKTxJAWlkFiS9phgTVFahtAVSUvzotPZVML1kt6VdDoRelzSl5IebOebjtcVkp6R9Kmk"
            + "XyWdkvSjpH2SHvBwt+c2QyQNSrpN0n2S7pK0Mg8+d8I/KunPNgDnC0mre00JpWb+2aovEX5rEk/S0tqX16ckrZmuEvJmgZAT"
            + "NAWXDSLgkYveWVG8bJlgPfC9e66UMcdYS1QN6IwAdzhUqWQfUkWsbJghCzrqcISnEUlfSTrTpLR+cTpzr+REgsuBIdN6kVSy"
            + "1VsF3OlWXsB54GnggM3hKuBVYLvhirKN2y7pjLMczEKOhhD+6RgJxoAl6UZJo5o5ihawMyv3S/rOpdlWNGpzb5kyW/l1yTS3"
            + "A1gJTJgPdqvFGBF9/JMoeAihHktr4COHLn3979uEzXmHydCRAhY2LRQXCD0UBN9M0li7IBjnfxJ4ufAguFDSYNFAqNVveB4N"
            + "B1x6GwgVcKbQCgJX/JjZgMJdDaKJItZJ2mBtXXKuWJrzxVCW8JKWSNppflxNVnfE+pY4JZTmZDncRPg1ko7l2CQ55k05Farn"
            + "N0SaYIdVtmr+0LSW+HHdRfJT9kxwPGZkS6zTTdF2ef0gsNFF60ZGFonfxTGHuHD8VnF5fvY3RaeKAyzI+eOyaPJHJL1k7UjS"
            + "F8du6Klt8TYHI1m8GsAtwFq3ymXgnRDCCwnvtw3V1Z11/Ab8VMBhyfQPRlxaGu4Q00fENhaDmFV0A/Z+aXJo0g0abufCeU5n"
            + "hml+OEqTLa6SW/3jIYTzksohhGqckH13HFjhxjZyHJTksep4ODpMm/PBSg73+Bl4rINCKD5/bfzsVuKSPhdEi0hvFTf3lq4+"
            + "nQsSzXgNcvESRMT0m0MIBxL+w8B+Ll6uiFj/bCcRP8kUuS9IdHJFptlzZXOTp4C3kuA2AewC4qnxI8DrXDgy98FyB7DPVrDe"
            + "ofCxEBovLJVMBXVJWmabEY2M0raaQGJ/i2xU0rKiQVnRlV27Fq/VbHLRvZahjFrSJ0mbkgqxN67JTSN9bnVCN1xZO5lxn2Dr"
            + "FBFnz+8nRiUMSTrcIk8fljQ0m8KHbiohYnFJ64G7gdXW/RfwbQjhh3TsvNxZLirAzikLyNgjuKQanPd/ouhTn/rUpz71qbfp"
            + "fwqfxkjM52NSAAAAAElFTkSuQmCC";
    private static final String B64_DOTS = "iVBORw0KGgoAAAANSUhEUgAAAEAAAABACAYAAACqaXHeAAAAvklEQVR42u3W0QqCMBiG4X/aJXjX4iV1Bx105LUIUm8nvyBF"
            + "ISW06H1gyOY+5oZsi5AkSZIkSZIkSZKeAgrQruotUH4l//Hk33lXS36XyQMd0AOnLD3Qbf3Ab+U/nXyTv14HjDwa810Bmtry"
            + "eyzAIZ9DDjgBlyxTtg3rvjXl99j0lt/vvBp4sdTP9/1ryL/SxJ/btAClFCJiOXaOmZsj4pplzrZj9mkzU0XeTdBj0IuQV2FJ"
            + "kiRJkiRJkiT9uxvW1Q42YrOL7wAAAABJRU5ErkJggg==";
    private static final String B64_CROWN = "iVBORw0KGgoAAAANSUhEUgAAAEAAAABACAYAAACqaXHeAAAFOklEQVR42u1aTWgVVxT+zrxniAGzkCiloEkbk01Bgxsj7i24"
            + "aovQTXVdUMGt2bt3VQruLG7cCIJgQRcuKoLoQrCLpIgkioFiKoUkbd+b+brouXI4nXlz5/GeeeI98JjJ/Tvf+e6559x7J0CS"
            + "JEmSJEmSJEmSJEmSvGchKSTlYzW+Vfb+0cy8PneT3G3LPiTXbZHM+uib6fMCyVX9XbB1TcdTLPJeZ88b1ND4I/y/HOl3vCps"
            + "MZI1NV5ESHI/ya9ILohI0WANB33fASCAf/RHLYvGRLKluhcUy37FJsOa+Uxd/wuSazprOclLWt/upTxEfJLjJJ+b/rm+P9c6"
            + "iRinre+XTP81xSb9LKUYAoLSq6rwL5KFvi/VkRC8hORJYzzd+8leWcEZv6R9CsVCklct1mFF7vsKuKvKOzEkGAKuafuOISC8"
            + "X6sioML4jmLoKqb7Q8koxvgx576MIcH030vyjelH9/6G5F5vRI3xdMtobOAkmOh9kOR2hQGVJIR3kme0Tdf0K1zZGWdwnfEW"
            + "yzbJg/2m1NpdG8kTFcYXvUgwBN5xxloJZXdc0K0yvqgg4cTAd5cGxNmSGfQAPAm79DmjM1QYl13WX3DjQtvMuL5LbuwyvQHT"
            + "2SaBsKmbzOuzCNwAuAhgHYBoeRtAF8Blkksi0tGlcBrAOIDc9P9Bf2HMXNuc1j1HR4m8rGO2tZ2ozouKwWKaH9rBheQNNxPb"
            + "JCdIHiW54QKS94THZqaCF3yuv9xEc5J8XDHzYewN1TlhYlJoc2MYSyAEs0dO2QrJCa07XkJCeP5Ecsu56gMz/gNXt6V9ysba"
            + "IHlc+00oBovp0UCzgDF+D8l1p+xeSI/6XCwhoagIdueNjvMVwbEoMX7R6bznMK2T3BNLQkwMCIN8CmDK1f2mz5xkW0QeAjgF"
            + "4A8dO6zX3MSMFoBNADfNODe1rGXWdG7iSqZjnhKRhxrgcochyJRitdgHQsC0AixM3XJoIyLdHiS0jFEEcFdEXukxtiUirwDc"
            + "1bpgWKvKeBHpGlzLBk/QNT0MAuaMklC2YmYWPUjIzVgC4Lq6pwAIh5/rpj6QVWU8jKesmLELh1UGuQe4UpKLD1ecy9slMeFv"
            + "s44n/Z0gycmKtotled1srg6X7EGuDOxQZFLgbadko2zfXkHCSxPMzlXdCZI8ZwLeyyrjS84XGw7b7YGkQqMkI/nMKXlaF2WN"
            + "YftIfk1yoQdhQdeCtt0XY4R60VOH7ZnxEBkEAVMk3zoltyIBZrFXaE3aOoJvOWxvSU7FEJBFBsADACY18NBngJ4D/Hdt9e4S"
            + "VUSKmrbvLjl7tXW6l01gpGI9EIMvi8wSn5ko6zNAfRoRoYjkEQZBRAptywbO6jOBKOZaG2MPQ3OG4awsBe7UDb3DkpmyuUGe"
            + "Buddnw6A1REiYFUxZRWY+yYgbGBmXfnvAF6PEAGvFZOVWWdDMwLMN4Axs7UMsiYim6HNTlkfvgOIyCaANVc9TXKs7ltBuybC"
            + "EsAn+rPyQlNQi2S+w1/qAoYXAI6Z8oB71djSmICQAsddCnwiInmde70nydVjnwD41uAcV+yrvVJhDAGz5hAU2n9D8qiLuju2"
            + "EhTbjLEpnApnAfzSLwE+mtIMdMy52yiJdffaTNCOiLCHzDneXkAWI2Z4ZoJ6uFc4VJepYpbAr+pOds/v/x412WWw99wOS91B"
            + "CMAEgB8BfKlGj/p/coTZ/xnA9wC2QspsREAJIZPGxWSEjQeAQkT+HNit8FC+tw+bCf20FnvfF3038KHITu5QkyRJkiRJkiRJ"
            + "kiRJMvryL+0ea7qsCQXYAAAAAElFTkSuQmCC";

    private static final Map<String, Identifier> CACHE = new HashMap<>();

    private JayverIcons() {
    }

    public static Identifier person() {
        return get("person", B64_PERSON);
    }
    public static Identifier persons() {
        return get("persons", B64_PERSONS);
    }
    public static Identifier gear() {
        return get("gear", B64_GEAR);
    }
    public static Identifier globe() {
        return get("globe", B64_GLOBE);
    }
    public static Identifier power() {
        return get("power", B64_POWER);
    }
    public static Identifier grid() {
        return get("grid", B64_GRID);
    }
    public static Identifier layout() {
        return get("layout", B64_LAYOUT);
    }
    public static Identifier sliders() {
        return get("sliders", B64_SLIDERS);
    }
    public static Identifier dots() {
        return get("dots", B64_DOTS);
    }
    public static Identifier crown() {
        return get("crown", B64_CROWN);
    }

    private static Identifier get(String key, String b64) {
        Identifier existing = CACHE.get(key);
        if (existing != null) {
            return existing;
        }
        Identifier id = Identifier.of("jayver", "dynamic/icon_" + key);
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null) {
            return id;
        }
        try (ByteArrayInputStream in = new ByteArrayInputStream(Base64.getDecoder().decode(b64))) {
            NativeImage img = NativeImage.read(in);
            client.getTextureManager().registerTexture(id, new LinearIconTexture("jayver_icon_" + key, img));
        } catch (Exception ignored) {
        }
        CACHE.put(key, id);
        return id;
    }

    private static final class LinearIconTexture extends NativeImageBackedTexture {
        LinearIconTexture(String label, NativeImage image) {
            super(() -> label, image);
            this.sampler = RenderSystem.getSamplerCache().get(
                    AddressMode.CLAMP_TO_EDGE, AddressMode.CLAMP_TO_EDGE,
                    FilterMode.LINEAR, FilterMode.LINEAR, false);
        }
    }
}
