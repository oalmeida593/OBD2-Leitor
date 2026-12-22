package com.example.obd

/**
 * Catálogo local ilustrativo com códigos OBD-II genéricos (SAE J2012) mais frequentes.
 * Não substitui documentação oficial do fabricante.
 */
object DtcCatalog {

    private val entries: Map<String, DtcDescription> = listOf(
        // Powertrain — Combustível, Ar e Sensores
        DtcDescription(
            code = "P0100",
            title = "Falha no circuito do sensor MAF",
            subsystem = "Admissão / Medição de ar",
            explanation = "A central detectou sinal ausente ou fora da faixa esperada no sensor de fluxo de massa de ar (MAF).",
            commonChecks = listOf(
                "Verificar conector elétrico e chicote do sensor MAF.",
                "Inspecionar filtro de ar e possíveis entradas falsas de ar na admissão.",
                "Avaliar leitura do sensor com equipamento de diagnóstico.",
            ),
        ),
        DtcDescription(
            code = "P0101",
            title = "Desempenho / faixa do sensor MAF",
            subsystem = "Admissão / Medição de ar",
            explanation = "O sinal de fluxo de ar não corresponde ao esperado para a rotação e abertura da borboleta.",
            commonChecks = listOf(
                "Conferir vazamentos de ar após o sensor MAF.",
                "Inspecionar obstrução no filtro ou duto de admissão.",
                "Verificar sujeira ou desgaste no elemento do MAF.",
            ),
        ),
        DtcDescription(
            code = "P0106",
            title = "Faixa/desempenho do sensor MAP",
            subsystem = "Admissão / Pressão",
            explanation = "A leitura do sensor de pressão absoluta do coletor (MAP) divergiu dos parâmetros esperados.",
            commonChecks = listOf(
                "Checar mangueira de vácuo do coletor (quando aplicável).",
                "Inspecionar vedação e conector do sensor MAP.",
            ),
        ),
        DtcDescription(
            code = "P0113",
            title = "Sinal alto no sensor IAT (temp. ar)",
            subsystem = "Admissão / Temperatura",
            explanation = "Indica circuito aberto ou curto ao positivo no sensor de temperatura do ar admitido.",
            commonChecks = listOf(
                "Conferir se o conector está solto ou oxidado.",
                "Inspecionar chicote do sensor IAT/MAF.",
            ),
        ),
        DtcDescription(
            code = "P0115",
            title = "Falha no sensor ECT (temp. líquido)",
            subsystem = "Arrefecimento",
            explanation = "Problema elétrico no circuito do sensor de temperatura do líquido de arrefecimento.",
            commonChecks = listOf(
                "Verificar conector e integridade dos fios do sensor ECT.",
                "Conferir nível do líquido de arrefecimento.",
            ),
        ),
        DtcDescription(
            code = "P0118",
            title = "Sinal alto no sensor ECT",
            subsystem = "Arrefecimento",
            explanation = "A leitura de temperatura permanece extremamente baixa/alta por circuito aberto ou sensor defeituoso.",
            commonChecks = listOf(
                "Inspecionar plugue do sensor de temperatura.",
                "Testar resistência do sensor com multímetro.",
            ),
        ),
        DtcDescription(
            code = "P0120",
            title = "Falha no sensor TPS (borboleta)",
            subsystem = "Aceleração / Corpo de borboleta",
            explanation = "Sinal irregular no circuito do sensor de posição da borboleta.",
            commonChecks = listOf(
                "Checar conector do corpo de borboleta.",
                "Inspecionar chicote e aterramento do TPS.",
            ),
        ),
        DtcDescription(
            code = "P0128",
            title = "Temperatura de arrefecimento abaixo do ideal",
            subsystem = "Arrefecimento",
            explanation = "O motor demorou mais que o esperado para atingir a temperatura normal de trabalho.",
            commonChecks = listOf(
                "Válvula termostática travada aberta.",
                "Conferir calibração/leitura do sensor ECT.",
            ),
        ),
        DtcDescription(
            code = "P0130",
            title = "Falha no circuito da sonda lambda (B1S1)",
            subsystem = "Injeção / Emissões",
            explanation = "Anomalia elétrica no sinal do sensor de oxigênio pré-catalisador (banco 1, sensor 1).",
            commonChecks = listOf(
                "Checar chicote próximo ao escapamento quanto a danos térmicos.",
                "Verificar conector e aterramento da sonda.",
            ),
        ),
        DtcDescription(
            code = "P0133",
            title = "Resposta lenta da sonda lambda (B1S1)",
            subsystem = "Injeção / Emissões",
            explanation = "O sensor de oxigênio pré-catalisador está alternando entre mistura rica e pobre mais devagar que o normal.",
            commonChecks = listOf(
                "Verificar vazamento no coletor de escape antes da sonda.",
                "Avaliar desgaste natural da sonda lambda.",
                "Checar qualidade do combustível e pressão de linha.",
            ),
        ),
        DtcDescription(
            code = "P0135",
            title = "Aquecedor da sonda lambda (B1S1)",
            subsystem = "Injeção / Emissões",
            explanation = "Falha no circuito de aquecimento interno da sonda lambda pré-catalisador.",
            commonChecks = listOf(
                "Checar fusível do circuito de aquecimento.",
                "Testar resistência do aquecedor no conector da sonda.",
            ),
        ),
        DtcDescription(
            code = "P0141",
            title = "Aquecedor da sonda lambda (B1S2)",
            subsystem = "Injeção / Emissões",
            explanation = "Falha no circuito de aquecimento da sonda lambda pós-catalisador (banco 1, sensor 2).",
            commonChecks = listOf(
                "Inspecionar chicote sob o assoalho do veículo.",
                "Verificar fusível e resistência do aquecedor.",
            ),
        ),
        DtcDescription(
            code = "P0171",
            title = "Sistema muito pobre (Banco 1)",
            subsystem = "Mistura ar/combustível",
            explanation = "A central detectou excesso de ar ou falta de combustível no banco 1 e atingiu o limite de correção.",
            commonChecks = listOf(
                "Procurar entradas falsas de ar na admissão e mangueiras de vácuo.",
                "Avaliar pressão da bomba e estado dos bicos injetores.",
                "Checar leitura dos sensores MAF/MAP e sonda lambda.",
            ),
        ),
        DtcDescription(
            code = "P0172",
            title = "Sistema muito rico (Banco 1)",
            subsystem = "Mistura ar/combustível",
            explanation = "Excesso de combustível ou pouco ar entrando no motor no banco 1.",
            commonChecks = listOf(
                "Verificar filtro de ar saturado.",
                "Checar bicos gotejando ou regulador de pressão com defeito.",
                "Inspecionar válvula de purga do cânister travada aberta.",
            ),
        ),
        DtcDescription(
            code = "P0174",
            title = "Sistema muito pobre (Banco 2)",
            subsystem = "Mistura ar/combustível",
            explanation = "Mistura excessivamente pobre detectada no banco 2 (motores em V ou boxer).",
            commonChecks = listOf(
                "Procurar vazamentos de vácuo e entradas de ar no coletor.",
                "Verificar alimentação de combustível e bicos injetores.",
            ),
        ),
        DtcDescription(
            code = "P0190",
            title = "Falha no sensor de pressão da flauta",
            subsystem = "Combustível",
            explanation = "Problema no sinal ou circuito do sensor de pressão do rail/flauta de combustível.",
            commonChecks = listOf(
                "Inspecionar conector elétrico e fiação do sensor.",
                "Conferir bomba de baixa/alta pressão (conforme motorização).",
            ),
        ),
        // Ignição e Falha de Combustão
        DtcDescription(
            code = "P0300",
            title = "Falha de ignição aleatória / múltiplos cilindros",
            subsystem = "Ignição / Combustão",
            explanation = "A central detectou falhas de queima distribuídas entre vários cilindros.",
            commonChecks = listOf(
                "Verificar velas, cabos e bobinas de ignição.",
                "Avaliar qualidade do combustível e pressão de linha.",
                "Checar entradas falsas de ar e compressão dos cilindros.",
            ),
        ),
        DtcDescription(
            code = "P0301",
            title = "Falha de ignição no cilindro 1",
            subsystem = "Ignição / Combustão",
            explanation = "Queima incompleta ou ausente identificada especificamente no cilindro 1.",
            commonChecks = listOf(
                "Inspecionar vela e bobina/cabo do cilindro 1.",
                "Verificar funcionamento do bico injetor do cilindro 1.",
            ),
        ),
        DtcDescription(
            code = "P0302",
            title = "Falha de ignição no cilindro 2",
            subsystem = "Ignição / Combustão",
            explanation = "Queima incompleta ou ausente identificada especificamente no cilindro 2.",
            commonChecks = listOf(
                "Inspecionar vela e bobina/cabo do cilindro 2.",
                "Verificar bico injetor do cilindro 2.",
            ),
        ),
        DtcDescription(
            code = "P0303",
            title = "Falha de ignição no cilindro 3",
            subsystem = "Ignição / Combustão",
            explanation = "Queima incompleta ou ausente identificada especificamente no cilindro 3.",
            commonChecks = listOf(
                "Inspecionar vela e bobina/cabo do cilindro 3.",
                "Verificar bico injetor do cilindro 3.",
            ),
        ),
        DtcDescription(
            code = "P0304",
            title = "Falha de ignição no cilindro 4",
            subsystem = "Ignição / Combustão",
            explanation = "Queima incompleta ou ausente identificada especificamente no cilindro 4.",
            commonChecks = listOf(
                "Inspecionar vela e bobina/cabo do cilindro 4.",
                "Verificar bico injetor do cilindro 4.",
            ),
        ),
        DtcDescription(
            code = "P0325",
            title = "Falha no sensor de detonação (Knock)",
            subsystem = "Ignição",
            explanation = "Circuito elétrico do sensor de detonação (banco 1) com sinal anômalo.",
            commonChecks = listOf(
                "Verificar conector, fiação e torque de fixação do sensor.",
            ),
        ),
        DtcDescription(
            code = "P0335",
            title = "Falha no sensor de rotação (CKP)",
            subsystem = "Sincronismo / Ignição",
            explanation = "Ausência ou ruído no sinal do sensor de posição do virabrequim.",
            commonChecks = listOf(
                "Checar conector, sujeira metálica no sensor e roda fônica.",
                "Inspecionar chicote próximo a correias e partes móveis.",
            ),
        ),
        DtcDescription(
            code = "P0340",
            title = "Falha no sensor de fase (CMP)",
            subsystem = "Sincronismo / Ignição",
            explanation = "Sinal do sensor de posição do comando de válvulas ausente ou incorreto.",
            commonChecks = listOf(
                "Inspecionar conector e chicote do sensor CMP.",
                "Conferir sincronismo de correia/corrente de comando.",
            ),
        ),
        // Catalisador, EVAP, EGR, Velocidade
        DtcDescription(
            code = "P0401",
            title = "Fluxo insuficiente na válvula EGR",
            subsystem = "Recirculação de gases",
            explanation = "A central detectou passagem de gases abaixo do esperado pelo sistema EGR.",
            commonChecks = listOf(
                "Verificar carbonização nos dutos e válvula EGR.",
                "Conferir mangueiras de vácuo ou atuador elétrico.",
            ),
        ),
        DtcDescription(
            code = "P0420",
            title = "Eficiência do catalisador abaixo do limite (B1)",
            subsystem = "Emissões / Escape",
            explanation = "A sonda pós-catalisador acompanha muito de perto a pré-catalisador, indicando baixa conversão de gases.",
            commonChecks = listOf(
                "Verificar vazamentos no escapamento entre as sondas.",
                "Avaliar funcionamento das sondas lambda antes de condenar o catalisador.",
                "Checar histórico de falhas de ignição ou mistura rica.",
            ),
        ),
        DtcDescription(
            code = "P0430",
            title = "Eficiência do catalisador abaixo do limite (B2)",
            subsystem = "Emissões / Escape",
            explanation = "Baixa eficiência de conversão catalítica detectada no banco 2.",
            commonChecks = listOf(
                "Inspecionar escape e sondas lambda do banco 2.",
            ),
        ),
        DtcDescription(
            code = "P0442",
            title = "Pequeno vazamento no sistema EVAP",
            subsystem = "Controle de vapores",
            explanation = "Pequena perda de pressão no sistema de recuperação de vapores de combustível.",
            commonChecks = listOf(
                "Conferir tampa do tanque mal fechada ou vedação gasta.",
                "Inspecionar mangueiras e válvula de purga do cânister.",
            ),
        ),
        DtcDescription(
            code = "P0455",
            title = "Grande vazamento no sistema EVAP",
            subsystem = "Controle de vapores",
            explanation = "Vazamento acentuado no circuito de vapores do tanque/cânister.",
            commonChecks = listOf(
                "Verificar se a tampa do combustível está fechada corretamente.",
                "Checar mangueiras desconectadas ou rompidas.",
            ),
        ),
        DtcDescription(
            code = "P0500",
            title = "Falha no sensor de velocidade (VSS)",
            subsystem = "Velocidade / Transmissão",
            explanation = "Ausência de sinal de velocidade do veículo para a ECU.",
            commonChecks = listOf(
                "Conferir conector do sensor VSS ou módulo ABS responsável pelo sinal.",
            ),
        ),
        DtcDescription(
            code = "P0505",
            title = "Falha no controle de marcha lenta",
            subsystem = "Admissão / Marcha lenta",
            explanation = "A central não conseguiu manter a rotação de marcha lenta dentro da faixa alvo.",
            commonChecks = listOf(
                "Verificar sujeira no corpo de borboleta ou atuador de marcha lenta.",
                "Procurar entradas falsas de ar na admissão.",
            ),
        ),
        DtcDescription(
            code = "P0562",
            title = "Tensão do sistema muito baixa",
            subsystem = "Alimentação elétrica",
            explanation = "A tensão de bateria/alternador lida pela central caiu abaixo do limite operacional.",
            commonChecks = listOf(
                "Testar saúde da bateria e carga do alternador.",
                "Checar cabos, bornes oxidados e aterramentos principais.",
            ),
        ),
        DtcDescription(
            code = "P0606",
            title = "Erro interno no processador da ECU",
            subsystem = "Unidade de controle",
            explanation = "Autoteste interno da central eletrônica reportou anomalia de processamento.",
            commonChecks = listOf(
                "Verificar alimentação e aterramento estável da ECU.",
                "Requer diagnóstico especializado em oficina.",
            ),
        ),
        DtcDescription(
            code = "P0700",
            title = "Solicitação de luz de falha pela transmissão",
            subsystem = "Transmissão automática",
            explanation = "O módulo de câmbio registrou um código interno e pediu ao motor para acender a luz de anomalia.",
            commonChecks = listOf(
                "Necessário scanner com suporte a módulo TCM para ler o código específico.",
            ),
        ),
        // Chassis (C)
        DtcDescription(
            code = "C0035",
            title = "Circuito do sensor de roda dianteira esquerda",
            subsystem = "ABS / Controle de estabilidade",
            explanation = "Sinal ausente ou irregular no sensor de velocidade da roda dianteira esquerda.",
            commonChecks = listOf(
                "Verificar fiação e sujeira na roda fônica/anel magnético.",
                "Nota: códigos ABS costumam exigir leitura específica do módulo.",
            ),
        ),
        DtcDescription(
            code = "C0040",
            title = "Circuito do sensor de roda dianteira direita",
            subsystem = "ABS / Controle de estabilidade",
            explanation = "Sinal ausente ou irregular no sensor de velocidade da roda dianteira direita.",
            commonChecks = listOf(
                "Inspecionar conector, chicote e anel do ABS da roda dianteira direita.",
            ),
        ),
        DtcDescription(
            code = "C0561",
            title = "Dados inválidos armazenados no sistema TCS/ESC",
            subsystem = "Controle de tração",
            explanation = "O módulo de estabilidade recebeu falha de outro módulo (frequentemente motor) e desativou funções.",
            commonChecks = listOf(
                "Resolver primeiro eventuais códigos P/U presentes.",
            ),
        ),
        // Body (B)
        DtcDescription(
            code = "B0001",
            title = "Circuito do estágio 1 do airbag do motorista",
            subsystem = "Segurança / SRS",
            explanation = "Código genérico referente ao circuito de disparo do airbag frontal do motorista.",
            commonChecks = listOf(
                "Não manipule o sistema SRS sem procedimento de segurança adequado.",
                "Encaminhe para profissional habilitado.",
            ),
        ),
        // Network (U)
        DtcDescription(
            code = "U0001",
            title = "Barramento CAN de alta velocidade",
            subsystem = "Rede de comunicação",
            explanation = "Falha elétrica ou perda de comunicação no barramento CAN principal do veículo.",
            commonChecks = listOf(
                "Verificar tensão da bateria e aterramentos.",
                "Checar conectores de diagnóstico e chicote CAN.",
            ),
        ),
        DtcDescription(
            code = "U0100",
            title = "Perda de comunicação com ECM/PCM",
            subsystem = "Rede CAN",
            explanation = "Outro módulo deixou de receber mensagens da central eletrônica do motor.",
            commonChecks = listOf(
                "Checar alimentação da ECU, fusíveis e bateria.",
                "Verificar se o problema ocorre apenas com ignição ligada.",
            ),
        ),
        DtcDescription(
            code = "U0101",
            title = "Perda de comunicação com módulo TCM",
            subsystem = "Rede CAN",
            explanation = "Falha de comunicação com o módulo de controle da transmissão automática.",
            commonChecks = listOf(
                "Verificar conector do câmbio, fusíveis e bateria.",
            ),
        ),
        DtcDescription(
            code = "U0121",
            title = "Perda de comunicação com módulo ABS",
            subsystem = "Rede CAN",
            explanation = "Os módulos do veículo não estão se comunicando com a central do ABS.",
            commonChecks = listOf(
                "Checar fusíveis e aterramento do módulo ABS.",
                "Inspecionar bateria baixa (causa comum de falsos códigos U).",
            ),
        ),
        DtcDescription(
            code = "U0140",
            title = "Perda de comunicação com BCM",
            subsystem = "Rede CAN",
            explanation = "Falha de comunicação com o módulo de controle da carroceria (BCM).",
            commonChecks = listOf(
                "Conferir alimentação, conectores e fusíveis do BCM.",
            ),
        ),
    ).associateBy { it.code }

    fun lookup(code: String): DtcDescription? = entries[code.uppercase()]

    val count: Int get() = entries.size
}
