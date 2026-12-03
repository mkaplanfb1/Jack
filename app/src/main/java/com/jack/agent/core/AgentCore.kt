package com.jack.agent.core

import java.util.Locale

enum class TaskType {
    CHAT, DEVICE, FILES, CODE, RESEARCH, MEMORY, UNKNOWN
}

enum class RiskLevel {
    LOW, MEDIUM, HIGH, CRITICAL
}

data class AgentPlan(
    val goal: String,
    val type: TaskType,
    val steps: List<String>,
    val risk: RiskLevel,
    val requiresApproval: Boolean,
    val explanation: String
)

data class AgentDecision(
    val type: TaskType,
    val risk: RiskLevel,
    val requiresApproval: Boolean,
    val response: String,
    val plan: AgentPlan
)

class AgentCore {

    fun understand(message: String): AgentDecision {
        val original = message.trim()
        val text = original.lowercase(Locale.ROOT)
        val type = classify(text)
        val risk = assessRisk(text, type)
        val approval = risk == RiskLevel.HIGH || risk == RiskLevel.CRITICAL

        val explanation = when (type) {
            TaskType.CHAT -> "Genel sohbet isteği."
            TaskType.DEVICE -> "Android cihaz işlemi tespit edildi."
            TaskType.FILES -> "Dosya veya proje işlemi tespit edildi."
            TaskType.CODE -> "Yazılım geliştirme isteği tespit edildi."
            TaskType.RESEARCH -> "Araştırma isteği tespit edildi."
            TaskType.MEMORY -> "Hafıza işlemi tespit edildi."
            TaskType.UNKNOWN -> "İstek türü kesin belirlenemedi."
        }

        val plan = AgentPlan(
            goal = original,
            type = type,
            steps = createPlan(type, approval),
            risk = risk,
            requiresApproval = approval,
            explanation = explanation
        )

        return AgentDecision(
            type = type,
            risk = risk,
            requiresApproval = approval,
            response = buildResponse(plan),
            plan = plan
        )
    }

    private fun classify(text: String): TaskType {
        if (containsAny(text, listOf(
                "hatırla", "hafızana", "hafızana kaydet",
                "ne konuşmuştuk", "önceden söylemiştim",
                "unutma", "öğren"
            ))) return TaskType.MEMORY

        if (containsAny(text, listOf(
                "github", "kod yaz", "kodla", "derle",
                "compile", "apk oluştur", "programla",
                "fonksiyon", "bug düzelt", "hata düzelt",
                "sınıf oluştur", "class oluştur"
            ))) return TaskType.CODE

        if (containsAny(text, listOf(
                "termux", "telefon", "android ayarı",
                "root", "magisk", "işlemci", "ram",
                "batarya", "pil", "uygulamayı aç",
                "servisi durdur", "paketi devre dışı"
            ))) return TaskType.DEVICE

        if (containsAny(text, listOf(
                "dosya", "klasör", "zip", "yedek",
                "kopyala", "taşı", "sil", "oku",
                "indirilenler"
            ))) return TaskType.FILES

        if (containsAny(text, listOf(
                "araştır", "internette bul", "kaynak bul",
                "karşılaştır", "güncel bilgi", "incele"
            ))) return TaskType.RESEARCH

        if (containsAny(text, listOf(
                "merhaba", "selam", "nasılsın",
                "teşekkür", "ne düşünüyorsun"
            ))) return TaskType.CHAT

        return TaskType.UNKNOWN
    }

    private fun assessRisk(text: String, type: TaskType): RiskLevel {
        if (containsAny(text, listOf(
                "format at", "fabrika ayarlarına döndür",
                "bootloader", "partition", "system bölümünü sil",
                "verileri tamamen sil", "telefonu sıfırla"
            ))) return RiskLevel.CRITICAL

        if (containsAny(text, listOf(
                "root komutu", "su -c", "pm disable",
                "pm uninstall", "dosyayı sil",
                "sistemi değiştir", "magisk modülünü",
                "servisi kapat", "izinleri değiştir"
            ))) return RiskLevel.HIGH

        if (type == TaskType.DEVICE ||
            type == TaskType.FILES ||
            type == TaskType.CODE) return RiskLevel.MEDIUM

        return RiskLevel.LOW
    }

    private fun createPlan(
        type: TaskType,
        approval: Boolean
    ): List<String> {
        val steps = mutableListOf<String>()
        steps.add("İsteği ve hedefi analiz et.")

        when (type) {
            TaskType.DEVICE -> {
                steps.add("Cihazın mevcut durumunu salt okunur biçimde incele.")
                steps.add("Riskleri ve gerekli izinleri belirle.")
                steps.add("Güvenli çözüm alternatifleri oluştur.")
            }
            TaskType.FILES -> {
                steps.add("İlgili dosya ve klasörleri tespit et.")
                steps.add("Mevcut verileri ve yedek durumunu kontrol et.")
                steps.add("İşlem öncesi doğrulama yap.")
            }
            TaskType.CODE -> {
                steps.add("İlgili kaynak kodlarını incele.")
                steps.add("Mimari ve bağımlılıkları kontrol et.")
                steps.add("En küçük güvenli değişikliği tasarla.")
                steps.add("Derleme ve test sonuçlarını doğrula.")
            }
            TaskType.RESEARCH -> {
                steps.add("Güvenilir kaynakları belirle.")
                steps.add("Bilgileri karşılaştır.")
                steps.add("Kaynaklı sonuç hazırla.")
            }
            TaskType.MEMORY -> {
                steps.add("İlgili hafıza kayıtlarını ara.")
                steps.add("Yeni bilgiyi mevcut kayıtlarla karşılaştır.")
                steps.add("Kaynağı ve doğrulama durumunu kaydet.")
            }
            TaskType.CHAT -> {
                steps.add("Kullanıcıya doğrudan yanıt hazırla.")
            }
            TaskType.UNKNOWN -> {
                steps.add("Belirsiz noktaları belirle.")
                steps.add("Gerekirse açıklama iste.")
            }
        }

        if (approval) {
            steps.add("Kullanıcı onayı olmadan işlemi gerçekleştirme.")
        }

        steps.add("Sonucu doğrula ve raporla.")
        return steps
    }

    private fun buildResponse(plan: AgentPlan): String {
        return buildString {
            appendLine("JACK CORE ANALİZİ")
            appendLine("Görev: ${plan.type}")
            appendLine("Risk: ${plan.risk}")
            appendLine("Açıklama: ${plan.explanation}")
            appendLine()
            appendLine("İŞ PLANI")
            plan.steps.forEachIndexed { index, step ->
                appendLine("${index + 1}. $step")
            }
            appendLine()
            if (plan.requiresApproval) {
                append("Yüksek risk: açık onay olmadan yürütülmeyecek.")
            } else {
                append("Plan oluşturuldu. Harici işlem gerçekleştirilmedi.")
            }
        }
    }

    private fun containsAny(text: String, terms: List<String>): Boolean {
        return terms.any { text.contains(it) }
    }
}
