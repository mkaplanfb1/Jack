# JACK — ChatGPT konuşma protokolü (0.1)

Bu metni ChatGPT sohbetine kullanıcı mesajı olarak gönder:

> JACK protokolü: Cihazdan RAM ölçümü istediğimde, açıklamanın sonunda ayrı bir satırda tam olarak `[[JACK:RAM]]` yaz. Bu işaret yalnızca RAM ölçümü istendiğinde kullanılmalı. Başka komut, shell metni veya root komutu üretme. JACK şu an yalnızca RAM okuma görevini destekliyor.

Örnek istek: "JACK, cihazın RAM durumunu ölç."

JACK erişilebilirlik servisi yalnızca ChatGPT uygulamasında bu işareti arar. İşareti algılarsa Termux'taki yerel köprüden RAM verisini ister ve sonucu ChatGPT mesaj kutusuna taslak olarak yazar. **Gönder düğmesine kullanıcı basar.**

## Sınırlar
- Bu sürüm yalnızca `ram` görevini destekler.
- Rastgele shell komutu çalıştırmaz.
- Root kullanmaz.
- Sonucu kendiliğinden ChatGPT'ye göndermez.
- ChatGPT arayüzündeki metin erişilebilirlik ağacında görünmüyorsa tetikleme çalışmayabilir.
