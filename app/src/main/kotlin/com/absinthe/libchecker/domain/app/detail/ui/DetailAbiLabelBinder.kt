package com.absinthe.libchecker.domain.app.detail.ui

import androidx.fragment.app.FragmentActivity
import com.absinthe.libchecker.domain.app.detail.abi.AppDetailAbiLabelData
import com.absinthe.libchecker.domain.app.detail.feature.multiArchFeatureDialogSpec
import com.absinthe.libchecker.domain.app.detail.ui.adapter.node.AbiLabelNode
import com.absinthe.libchecker.domain.app.detail.ui.view.DetailHeaderView

class DetailAbiLabelBinder(
  private val activity: FragmentActivity,
  private val detailsTitleView: DetailHeaderView,
  private val tintAbiLabels: () -> Boolean
) {
  fun bind(abiLabelData: AppDetailAbiLabelData) {
    val abiLabelsList = abiLabelData.labels.map { label ->
      val action = if (label.opensMultiArchInfo) {
        { FeaturesDialog.show(activity, multiArchFeatureDialogSpec()) }
      } else {
        null
      }
      AbiLabelNode(
        abi = label.abi,
        active = label.isActive,
        contentDescription = label.contentDescription,
        is64Bit = label.is64Bit,
        action = action
      )
    }

    detailsTitleView.setAbiLabels(abiLabelsList, tintAbiLabels())
  }
}
