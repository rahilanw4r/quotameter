package com.bootscreen.quotameter.core.data.local

import androidx.room.TypeConverter
import com.bootscreen.quotameter.core.data.model.ConnectionStatus
import com.bootscreen.quotameter.core.data.model.DataState
import com.bootscreen.quotameter.core.data.model.Platform
import com.bootscreen.quotameter.core.data.model.QuotaEventType
import com.bootscreen.quotameter.core.data.model.WindowKind

class QuotaMeterConverters {
    @TypeConverter fun platformToString(value: Platform) = value.name
    @TypeConverter fun stringToPlatform(value: String) = Platform.valueOf(value)
    @TypeConverter fun statusToString(value: ConnectionStatus) = value.name
    @TypeConverter fun stringToStatus(value: String) = ConnectionStatus.valueOf(value)
    @TypeConverter fun dataStateToString(value: DataState) = value.name
    @TypeConverter fun stringToDataState(value: String) = DataState.valueOf(value)
    @TypeConverter fun windowKindToString(value: WindowKind) = value.name
    @TypeConverter fun stringToWindowKind(value: String) = WindowKind.valueOf(value)
    @TypeConverter fun eventTypeToString(value: QuotaEventType) = value.name
    @TypeConverter fun stringToEventType(value: String) = QuotaEventType.valueOf(value)
}
